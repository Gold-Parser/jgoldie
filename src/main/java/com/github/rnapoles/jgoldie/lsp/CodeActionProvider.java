package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.grmc.ast.BuiltinCharSets;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Definition;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Kind;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Symbol;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Quick fixes ({@code textDocument/codeAction}, kind {@code quickfix}) for the diagnostics the client passes back:
 *
 * <ul>
 *   <li><b>Compiler suggestion</b> (a syntax error that one inserted or deleted token repairs): applies it. The
 *       diagnostic carries it in {@code data.fix} (see {@link DiagnosticsProvider}).</li>
 *   <li><b>Undefined nonterminal, set or terminal</b>: change it to a similarly spelt defined name, or create a
 *       definition for it at the end of the file.</li>
 *   <li><b>No or invalid start symbol</b>: set {@code "Start Symbol"} to the first rule (or to a similar rule name).</li>
 *   <li><b>Unused terminal / unreachable nonterminal</b> (lint): remove its definition(s).</li>
 * </ul>
 *
 * <p><b>Decisions:</b> a fix is offered only for a diagnostic the client sent, so the editor decides what is relevant at
 * the cursor; the fixes are computed from the document, not from the message text, except for the two start-symbol
 * messages, which the compiler reports without a position of their own. At most three similar names are offered.
 */
public final class CodeActionProvider {
    private static final int MAX_SIMILAR = 3;

    public List<Map<String, Object>> actions(GrammarDocument doc, String uri, List<?> diagnostics) {
        List<Map<String, Object>> actions = new ArrayList<>();
        for (Object o : diagnostics) {
            Map<String, Object> diagnostic = Json.asObject(o);
            if (!"goldie".equals(diagnostic.get("source"))) {
                continue;
            }
            fromSuggestion(doc, uri, diagnostic, actions);
            String code = String.valueOf(diagnostic.get("code"));
            switch (code) {
                case "grammar" -> {
                    undefinedName(doc, uri, diagnostic, actions);
                    startSymbol(doc, uri, diagnostic, actions);
                }
                case "unused-terminal", "unreachable-nonterminal" -> removeDefinition(doc, uri, diagnostic, actions);
                default -> { }
            }
        }
        return actions;
    }

    // ---- the compiler's own suggestion ---------------------------------------------------------

    private static void fromSuggestion(GrammarDocument doc, String uri, Map<String, Object> diagnostic,
                                       List<Map<String, Object>> actions) {
        Object fix = Json.get(diagnostic, "data", "fix");
        if (fix == null) {
            return;
        }
        String title = Json.string(fix, "title");
        Object range = Json.get(fix, "range");
        String text = Json.string(fix, "newText");
        if (title != null && range != null && text != null) {
            actions.add(action(capitalize(title), uri, diagnostic, List.of(edit(range, text)), true));
        }
    }

    // ---- undefined names -----------------------------------------------------------------------

    private void undefinedName(GrammarDocument doc, String uri, Map<String, Object> diagnostic,
                               List<Map<String, Object>> actions) {
        Symbol symbol = symbolIn(doc, diagnostic);
        if (symbol == null) {
            symbol = undefinedSetNamed(doc, String.valueOf(diagnostic.get("message")));
        }
        if (symbol == null || symbol.definition() || !doc.definitionsOf(symbol).isEmpty()) {
            return;
        }
        if (symbol.kind() == Kind.SET && BuiltinCharSets.createTable().contains(symbol.name())) {
            return;
        }
        final Symbol undefined = symbol;
        List<String> candidates = new ArrayList<>();
        for (Symbol s : doc.symbols()) {
            if (s.definition() && s.kind() == undefined.kind() && !candidates.contains(s.name())) {
                candidates.add(s.name());
            }
        }
        if (symbol.kind() == Kind.SET) {
            BuiltinCharSets.createTable().entries().forEach(e -> candidates.add(e.name()));
        }
        for (String similar : Similarity.closest(symbol.name(), candidates, MAX_SIMILAR)) {
            List<Object> edits = new ArrayList<>();
            for (Symbol use : doc.occurrencesOf(symbol)) {
                edits.add(edit(doc.positions().range(use.nameStart(), use.nameEnd()), similar));
            }
            actions.add(action("Change to '" + wrap(symbol.kind(), similar) + "'", uri, diagnostic, edits, false));
        }
        String title = "Create " + describe(symbol.kind()) + " '" + wrap(symbol.kind(), symbol.name()) + "'";
        actions.add(action(title, uri, diagnostic, List.of(appendDefinition(doc, symbol)), false));
    }

    /** The compiler reports an undefined set without a position of its own: {@code Character set is not defined: 'Name'}. */
    private static Symbol undefinedSetNamed(GrammarDocument doc, String message) {
        String prefix = "Character set is not defined: '";
        if (!message.startsWith(prefix) || !message.endsWith("'")) {
            return null;
        }
        String name = message.substring(prefix.length(), message.length() - 1);
        for (Symbol s : doc.symbols()) {
            if (s.kind() == Kind.SET && s.name().equalsIgnoreCase(name)) {
                return s;
            }
        }
        return null;
    }

    private static Map<String, Object> appendDefinition(GrammarDocument doc, Symbol symbol) {
        String text = doc.text();
        String stub = switch (symbol.kind()) {
            case NONTERMINAL -> "<" + symbol.name() + "> ::= ";
            case SET -> "{" + symbol.name() + "} = {Letter}";
            case TERMINAL -> symbol.name() + " = {Letter}+";
        };
        String lead = text.isEmpty() || text.endsWith("\n\n") ? "" : text.endsWith("\n") ? "\n" : "\n\n";
        int end = text.length();
        return edit(doc.positions().range(end, end), lead + stub + "\n");
    }

    private static String describe(Kind kind) {
        return switch (kind) {
            case NONTERMINAL -> "rule for";
            case SET -> "set";
            case TERMINAL -> "terminal";
        };
    }

    private static String wrap(Kind kind, String name) {
        return switch (kind) {
            case NONTERMINAL -> "<" + name + ">";
            case SET -> "{" + name + "}";
            case TERMINAL -> name;
        };
    }

    // ---- start symbol --------------------------------------------------------------------------

    private void startSymbol(GrammarDocument doc, String uri, Map<String, Object> diagnostic,
                             List<Map<String, Object>> actions) {
        String message = String.valueOf(diagnostic.get("message"));
        boolean missing = message.startsWith("No start symbol");
        boolean invalid = message.startsWith("Invalid start symbol");
        if (!missing && !invalid) {
            return;
        }
        List<String> rules = doc.definitions().stream().filter(d -> d.kind() == GrammarDocument.DefinitionKind.NONTERMINAL)
                .map(Definition::name).distinct().toList();
        if (rules.isEmpty()) {
            return;
        }
        Definition existing = doc.definitions().stream().filter(d -> d.kind() == GrammarDocument.DefinitionKind.PARAMETER
                && d.name().equalsIgnoreCase("Start Symbol")).findFirst().orElse(null);
        List<String> choices = new ArrayList<>();
        if (invalid && existing != null) {
            choices.addAll(Similarity.closest(stripBrackets(existing.body()), rules, MAX_SIMILAR));
        }
        if (!choices.contains(rules.get(0))) {
            choices.add(rules.get(0));
        }
        for (String choice : choices) {
            Map<String, Object> edit;
            if (existing != null) {
                int bodyStart = doc.text().indexOf(existing.body(), existing.nameEnd());
                edit = edit(doc.positions().range(bodyStart, bodyStart + existing.body().length()), "<" + choice + ">");
            } else {
                edit = edit(doc.positions().range(0, 0), "\"Start Symbol\" = <" + choice + ">\n\n");
            }
            actions.add(action("Set the start symbol to '<" + choice + ">'", uri, diagnostic, List.of(edit), false));
        }
    }

    private static String stripBrackets(String body) {
        String s = body.strip();
        return s.startsWith("<") && s.endsWith(">") && s.length() >= 2 ? s.substring(1, s.length() - 1) : s;
    }

    // ---- lint ----------------------------------------------------------------------------------

    private void removeDefinition(GrammarDocument doc, String uri, Map<String, Object> diagnostic,
                                  List<Map<String, Object>> actions) {
        String name = Json.string(diagnostic, "data", "symbol");
        if (name == null) {
            return;
        }
        boolean nonterminal = name.startsWith("<") && name.endsWith(">");
        String bare = nonterminal ? name.substring(1, name.length() - 1) : name;
        List<Object> edits = new ArrayList<>();
        for (Definition d : doc.definitions()) {
            boolean same = d.name().equalsIgnoreCase(bare)
                    && (nonterminal ? d.kind() == GrammarDocument.DefinitionKind.NONTERMINAL
                    : d.kind() == GrammarDocument.DefinitionKind.TERMINAL);
            if (same) {
                int[] range = doc.removalRange(d);
                edits.add(edit(doc.positions().range(range[0], range[1]), ""));
            }
        }
        if (!edits.isEmpty()) {
            actions.add(action("Remove " + (nonterminal ? "the rules of " : "the terminal ") + "'" + name + "'", uri,
                    diagnostic, edits, false));
        }
    }

    // ---- helpers -------------------------------------------------------------------------------

    /** The name inside the diagnostic's range. */
    private static Symbol symbolIn(GrammarDocument doc, Map<String, Object> diagnostic) {
        Object start = Json.get(diagnostic, "range", "start");
        if (start == null) {
            return null;
        }
        int offset = doc.positions().offset(Json.integer(start, 0, "line"), Json.integer(start, 0, "character"));
        for (Symbol s : doc.symbols()) {
            if (offset >= s.tokenStart() && offset < s.tokenEnd()) {
                return s;
            }
        }
        return null;
    }

    private static Map<String, Object> edit(Object range, String newText) {
        return Json.obj("range", range, "newText", newText);
    }

    private static Map<String, Object> action(String title, String uri, Map<String, Object> diagnostic,
                                              List<?> edits, boolean preferred) {
        Map<String, Object> action = Json.obj("title", title, "kind", "quickfix",
                "diagnostics", List.of(diagnostic), "edit", Json.obj("changes", Json.obj(uri, edits)));
        if (preferred) {
            action.put("isPreferred", true);
        }
        return action;
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
}
