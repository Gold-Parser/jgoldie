package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Check;
import com.github.rnapoles.jgoldie.model.Language;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A Language Server for GOLD grammar ({@code .grm}) files: diagnostics, go to definition, find references, rename and
 * completion, syntax highlighting (semantic tokens), formatting, document and workspace symbols, hover and quick fixes. It speaks JSON-RPC 2.0 over a {@link LspTransport} and handles one message at a time, so it needs no
 * locking.
 *
 * <p><b>Decisions:</b> documents are synchronised in full (the client sends the whole text on each change; grammars
 * are small and this avoids drift); diagnostics are published before the next message that is not a change, and
 * when no more input is waiting, so typing quickly does not compile every keystroke; positions are UTF-16.
 */
public final class LspServer {
    private static final int PARSE_ERROR = -32700;
    private static final int INVALID_REQUEST = -32600;
    private static final int METHOD_NOT_FOUND = -32601;
    private static final int INVALID_PARAMS = -32602;
    private static final int INTERNAL_ERROR = -32603;
    private static final int SERVER_NOT_INITIALIZED = -32002;
    private static final int REQUEST_FAILED = -32803;

    private enum State { CREATED, INITIALIZED, SHUT_DOWN }

    /** @param compiled the grammar compiled from {@code text}, once diagnostics ran for it; null if it did not compile */
    private record Document(String text, int version, GrammarDocument analysis, Language compiled) {}

    private final LspTransport transport;
    private final PrintStream log;
    private final boolean verbose;
    private DiagnosticsProvider diagnostics = new DiagnosticsProvider();
    private final DefinitionProvider definitions = new DefinitionProvider();
    private final RenameProvider renames = new RenameProvider();
    private final CompletionProvider completions = new CompletionProvider();
    private final HighlightProvider highlights = new HighlightProvider();
    private final OutlineProvider outline = new OutlineProvider();
    private final HoverProvider hovers = new HoverProvider();
    private final CodeActionProvider codeActions = new CodeActionProvider();
    private HighlightColors colors;
    private final Map<String, Document> documents = new HashMap<>();
    private final Set<String> pendingDiagnostics = new LinkedHashSet<>();
    private State state = State.CREATED;

    public LspServer(LspTransport transport, PrintStream log) {
        this(transport, log, false);
    }

    /** @param verbose log every message received and sent (method or response id) to {@code log} */
    public LspServer(LspTransport transport, PrintStream log, boolean verbose) {
        this(transport, log, verbose, HighlightColors.defaults());
    }

    /**
     * @param colors the highlight colours to report; a client can replace them with the {@code colorsFile}
     *               initialization option
     */
    public LspServer(LspTransport transport, PrintStream log, boolean verbose, HighlightColors colors) {
        this.transport = transport;
        this.log = log;
        this.verbose = verbose;
        this.colors = colors;
    }

    /** Serves until {@code exit} or the end of the input. @return the process exit code: 0 after a clean shutdown, else 1 */
    public int run() throws IOException {
        while (true) {
            String raw = transport.read();
            if (raw == null) {
                return state == State.SHUT_DOWN ? 0 : 1;
            }
            Object message;
            try {
                message = Json.parse(raw);
            } catch (Json.JsonException e) {
                send(errorResponse(null, PARSE_ERROR, e.getMessage()));
                continue;
            }
            String method = Json.string(message, "method");
            if (verbose) {
                log.println("<- " + (method != null ? method : "message")
                        + (Json.get(message, "id") != null ? " (id " + Json.get(message, "id") + ")" : ""));
            }
            if (!"textDocument/didChange".equals(method)) {
                flushDiagnostics();
            }
            if (handle(message)) {
                return state == State.SHUT_DOWN ? 0 : 1;
            }
            if (!transport.hasBufferedInput()) {
                flushDiagnostics();
            }
        }
    }

    /** @return true if the server should stop (after {@code exit}) */
    private boolean handle(Object message) throws IOException {
        String method = Json.string(message, "method");
        Object id = Json.get(message, "id");
        boolean isRequest = Json.asObject(message).containsKey("id") && method != null;
        if (method == null) {
            if (Json.asObject(message).containsKey("id")) {
                return false; // a response to a request we never sent
            }
            send(errorResponse(null, INVALID_REQUEST, "Missing method"));
            return false;
        }
        if (method.equals("exit")) {
            return true;
        }
        Object params = Json.get(message, "params");
        try {
            if (isRequest) {
                send(Json.obj("jsonrpc", "2.0", "id", id, "result", request(method, params)));
            } else {
                notification(method, params);
            }
        } catch (ResponseError e) {
            if (isRequest) {
                send(errorResponse(id, e.code, e.getMessage()));
            }
        } catch (RuntimeException e) {
            log.println("Internal error in " + method + ": " + e);
            if (isRequest) {
                send(errorResponse(id, INTERNAL_ERROR, "Internal error: " + e));
            }
        }
        return false;
    }

    private static final class ResponseError extends RuntimeException {
        private static final long serialVersionUID = 1L;
        final int code;

        ResponseError(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    // ---- requests ------------------------------------------------------------------------------

    private Object request(String method, Object params) {
        if (method.equals("initialize")) {
            if (state != State.CREATED) {
                throw new ResponseError(INVALID_REQUEST, "The server is already initialized");
            }
            state = State.INITIALIZED;
            applyColorsOption(params);
            applyLintOption(params);
            return initializeResult();
        }
        if (state == State.CREATED) {
            throw new ResponseError(SERVER_NOT_INITIALIZED, "The server is not initialized");
        }
        if (state == State.SHUT_DOWN) {
            throw new ResponseError(INVALID_REQUEST, "The server is shut down; only 'exit' is accepted");
        }
        return switch (method) {
            case "shutdown" -> {
                state = State.SHUT_DOWN;
                yield null;
            }
            case "textDocument/definition" -> {
                Target t = target(params);
                yield definitions.definition(t.doc.analysis, t.uri, t.offset);
            }
            case "textDocument/references" -> {
                Target t = target(params);
                yield definitions.references(t.doc.analysis, t.uri, t.offset,
                        Boolean.TRUE.equals(Json.get(params, "context", "includeDeclaration")));
            }
            case "textDocument/prepareRename" -> {
                Target t = target(params);
                yield rename(() -> renames.prepare(t.doc.analysis, t.offset));
            }
            case "textDocument/rename" -> {
                Target t = target(params);
                String newName = Json.string(params, "newName");
                if (newName == null) {
                    throw new ResponseError(INVALID_PARAMS, "Missing newName");
                }
                yield rename(() -> renames.rename(t.doc.analysis, t.uri, t.offset, newName));
            }
            case "textDocument/formatting" -> {
                Target t = target(params);
                yield format(t.doc);
            }
            case "textDocument/completion" -> {
                Target t = target(params);
                yield completions.complete(t.doc.analysis, t.offset);
            }
            case "textDocument/semanticTokens/full" -> {
                Target t = target(params);
                yield Json.obj("data", highlights.tokens(t.doc.analysis));
            }
            case "textDocument/semanticTokens/range" -> {
                Target t = target(params);
                Positions p = t.doc.analysis.positions();
                int from = p.offset(Json.integer(params, 0, "range", "start", "line"),
                        Json.integer(params, 0, "range", "start", "character"));
                int to = p.offset(Json.integer(params, 0, "range", "end", "line"),
                        Json.integer(params, 0, "range", "end", "character"));
                yield Json.obj("data", highlights.tokens(t.doc.analysis, from, to));
            }
            case "textDocument/documentSymbol" -> {
                Document doc = document(params);
                yield outline.documentSymbols(doc.analysis);
            }
            case "workspace/symbol" -> {
                Map<String, GrammarDocument> open = new java.util.LinkedHashMap<>();
                documents.forEach((uri, d) -> open.put(uri, d.analysis));
                yield outline.workspaceSymbols(Json.string(params, "query"), open);
            }
            case "textDocument/hover" -> {
                Target t = target(params);
                yield hovers.hover(t.doc.analysis, t.offset, t.doc.compiled).orElse(null);
            }
            case "textDocument/codeAction" -> {
                Document doc = document(params);
                Object diagnostics = Json.get(params, "context", "diagnostics");
                yield codeActions.actions(doc.analysis, Json.string(params, "textDocument", "uri"),
                        diagnostics instanceof List<?> list ? list : List.of());
            }
            case "goldie/highlightColors" -> highlightColors();
            default -> throw new ResponseError(METHOD_NOT_FOUND, "Method not supported: " + method);
        };
    }

    /** One edit that replaces the whole text, or none if it is already formatted. */
    private static Object format(Document doc) {
        String formatted;
        try {
            formatted = new com.github.rnapoles.jgoldie.format.GrammarFormatter().format(doc.text);
        } catch (com.github.rnapoles.jgoldie.format.FormatException e) {
            throw new ResponseError(REQUEST_FAILED, e.getMessage());
        }
        if (formatted.equals(doc.text)) {
            return List.of();
        }
        Positions positions = doc.analysis.positions();
        return List.of(Json.obj("range", positions.range(0, doc.text.length()), "newText", formatted));
    }

    private static Object rename(java.util.function.Supplier<Object> action) {
        try {
            return action.get();
        } catch (RenameProvider.RenameException e) {
            throw new ResponseError(REQUEST_FAILED, e.getMessage());
        }
    }

    private record Target(String uri, Document doc, int offset) {}

    private Document document(Object params) {
        String uri = Json.string(params, "textDocument", "uri");
        Document doc = uri == null ? null : documents.get(uri);
        if (doc == null) {
            throw new ResponseError(INVALID_PARAMS, "Unknown document: " + uri);
        }
        return doc;
    }

    private Target target(Object params) {
        String uri = Json.string(params, "textDocument", "uri");
        Document doc = document(params);
        int offset = doc.analysis.positions().offset(Json.integer(params, 0, "position", "line"),
                Json.integer(params, 0, "position", "character"));
        return new Target(uri, doc, offset);
    }

    private Map<String, Object> initializeResult() {
        Map<String, Object> capabilities = Json.obj(
                "positionEncoding", "utf-16",
                "textDocumentSync", Json.obj("openClose", true, "change", 1),
                "definitionProvider", true,
                "referencesProvider", true,
                "documentSymbolProvider", true,
                "workspaceSymbolProvider", true,
                "hoverProvider", true,
                "codeActionProvider", Json.obj("codeActionKinds", List.of("quickfix")),
                "documentFormattingProvider", true,
                "renameProvider", Json.obj("prepareProvider", true),
                "completionProvider", Json.obj("triggerCharacters", List.of("<", "{", "\""), "resolveProvider", false),
                "semanticTokensProvider", Json.obj("legend", HighlightProvider.legend(), "range", true, "full", true));
        return Json.obj("capabilities", capabilities,
                "serverInfo", Json.obj("name", "goldie-lsp", "version", GoldieInfo.VERSION));
    }

    /** The {@code colorsFile} initialization option replaces the colours given when the server was started. */
    private void applyColorsOption(Object params) {
        String file = Json.string(params, "initializationOptions", "colorsFile");
        if (file == null || file.isBlank()) {
            return;
        }
        try {
            HighlightColors loaded = HighlightColors.load(Path.of(file));
            loaded.warnings().forEach(w -> log.println("colorsFile " + file + ": " + w));
            colors = loaded;
        } catch (IOException | RuntimeException e) {
            log.println("Cannot read colorsFile " + file + ": " + e.getMessage() + " (keeping the current colours)");
        }
    }

    /**
     * The initialization options {@code lint} (false turns the lint warnings off), {@code lintInclude} (check codes to
     * add to the default ones, for example {@code left-recursion}) and {@code lintSkip} (codes to leave out, as in
     * {@code jgoldie lint --skip}).
     */
    private void applyLintOption(Object params) {
        Object options = Json.get(params, "initializationOptions");
        if (options == null) {
            return;
        }
        java.util.Set<Check> checks = new java.util.HashSet<>(DiagnosticsProvider.LintOptions.defaults().checks());
        if (Json.get(options, "lintInclude") instanceof List<?> include) {
            for (Object code : include) {
                try {
                    checks.add(Check.fromCode(String.valueOf(code)));
                } catch (IllegalArgumentException e) {
                    log.println("lintInclude: " + e.getMessage());
                }
            }
        }
        if (Json.get(options, "lintSkip") instanceof List<?> skip) {
            for (Object code : skip) {
                try {
                    checks.remove(Check.fromCode(String.valueOf(code)));
                } catch (IllegalArgumentException e) {
                    log.println("lintSkip: " + e.getMessage());
                }
            }
        }
        if (Boolean.FALSE.equals(Json.get(options, "lint"))) {
            checks.clear();
        }
        diagnostics = new DiagnosticsProvider(new DiagnosticsProvider.LintOptions(checks));
    }

    /** The custom request {@code goldie/highlightColors}: the look of each category and how it is sent as a token. */
    private Map<String, Object> highlightColors() {
        Map<String, Object> categories = new java.util.LinkedHashMap<>();
        for (HighlightCategory c : HighlightCategory.values()) {
            HighlightColors.Look look = colors.look(c);
            categories.put(c.key(), Json.obj("color", look.color(), "style", look.styles(),
                    "tokenType", c.tokenType(),
                    "tokenModifiers", c.modifier() == null ? List.of() : List.of(c.modifier())));
        }
        return Json.obj("categories", categories, "legend", HighlightProvider.legend());
    }

    // ---- notifications -------------------------------------------------------------------------

    private void notification(String method, Object params) {
        if (state != State.INITIALIZED) {
            return; // before initialize and after shutdown, notifications are dropped
        }
        switch (method) {
            case "textDocument/didOpen" -> {
                String uri = Json.string(params, "textDocument", "uri");
                String text = Json.string(params, "textDocument", "text");
                if (uri != null && text != null) {
                    store(uri, text, Json.integer(params, 0, "textDocument", "version"));
                }
            }
            case "textDocument/didChange" -> {
                String uri = Json.string(params, "textDocument", "uri");
                Object changes = Json.get(params, "contentChanges");
                if (uri != null && changes instanceof List<?> list && !list.isEmpty()) {
                    String text = Json.string(list.get(list.size() - 1), "text");
                    if (text != null) {
                        store(uri, text, Json.integer(params, 0, "textDocument", "version"));
                    }
                }
            }
            case "textDocument/didClose" -> {
                String uri = Json.string(params, "textDocument", "uri");
                if (uri != null && documents.remove(uri) != null) {
                    pendingDiagnostics.remove(uri);
                    publish(uri, null, List.of());
                }
            }
            default -> { } // initialized, didSave, $/cancelRequest, configuration changes: nothing to do
        }
    }

    private void store(String uri, String text, int version) {
        documents.put(uri, new Document(text, version, GrammarDocument.of(text), null));
        pendingDiagnostics.add(uri);
    }

    private void flushDiagnostics() {
        for (String uri : new ArrayList<>(pendingDiagnostics)) {
            Document doc = documents.get(uri);
            if (doc != null) {
                DiagnosticsProvider.Analysis analysis = diagnostics.analyse(doc.text, uri);
                documents.put(uri, new Document(doc.text, doc.version, doc.analysis, analysis.language()));
                publish(uri, doc.version, analysis.diagnostics());
            }
        }
        pendingDiagnostics.clear();
    }

    private void publish(String uri, Integer version, List<Map<String, Object>> list) {
        Map<String, Object> params = Json.obj("uri", uri);
        if (version != null) {
            params.put("version", version);
        }
        params.put("diagnostics", list);
        try {
            send(Json.obj("jsonrpc", "2.0", "method", "textDocument/publishDiagnostics", "params", params));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    // ---- output --------------------------------------------------------------------------------

    private static Map<String, Object> errorResponse(Object id, int code, String message) {
        return Json.obj("jsonrpc", "2.0", "id", id, "error", Json.obj("code", code, "message", message));
    }

    private void send(Map<String, Object> message) throws IOException {
        if (verbose) {
            Object method = message.get("method");
            log.println("-> " + (method != null ? method
                    : (message.containsKey("error") ? "error response" : "response") + " (id " + message.get("id") + ")"));
        }
        transport.write(Json.write(message));
    }
}
