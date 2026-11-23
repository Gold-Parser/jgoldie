package com.github.rnapoles.jgoldie.lsp;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Runs a whole client conversation through {@link LspServer} in memory and collects what the server sent. */
final class LspSession {
    private final ByteArrayOutputStream input = new ByteArrayOutputStream();
    private int nextId = 1;
    int exitCode;
    boolean verbose;
    /** What the server wrote to its log (standard error in real use). */
    String log = "";

    /** Adds a request; @return its id. */
    int request(String method, Object params) {
        int id = nextId++;
        add(Json.obj("jsonrpc", "2.0", "id", id, "method", method, "params", params));
        return id;
    }

    void notify(String method, Object params) {
        add(Json.obj("jsonrpc", "2.0", "method", method, "params", params));
    }

    void initialize() {
        request("initialize", Json.obj("capabilities", Json.obj()));
        notify("initialized", Json.obj());
    }

    void open(String text) {
        notify("textDocument/didOpen", Json.obj("textDocument",
                Json.obj("uri", LspFixtures.URI, "version", 1, "text", text)));
    }

    static Map<String, Object> textDocumentPosition(int line, int character) {
        return Json.obj("textDocument", Json.obj("uri", LspFixtures.URI),
                "position", Json.obj("line", line, "character", character));
    }

    private void add(Object message) {
        byte[] body = Json.write(message).getBytes(StandardCharsets.UTF_8);
        input.writeBytes(("Content-Length: " + body.length + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        input.writeBytes(body);
    }

    /** Runs the server until the input ends and returns every message it sent. */
    List<Map<String, Object>> run() {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream logBytes = new ByteArrayOutputStream();
        PrintStream logStream = new PrintStream(logBytes, true, StandardCharsets.UTF_8);
        try {
            exitCode = new LspServer(new LspTransport(new ByteArrayInputStream(input.toByteArray()), out),
                    logStream, verbose).run();
            log = logBytes.toString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        List<Map<String, Object>> messages = new ArrayList<>();
        LspTransport reader = new LspTransport(new ByteArrayInputStream(out.toByteArray()), new ByteArrayOutputStream());
        try {
            for (String json = reader.read(); json != null; json = reader.read()) {
                messages.add(Json.asObject(Json.parse(json)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return messages;
    }

    static Map<String, Object> responseTo(List<Map<String, Object>> messages, int id) {
        return messages.stream().filter(m -> Long.valueOf(id).equals(m.get("id")) || Integer.valueOf(id).equals(m.get("id")))
                .findFirst().orElseThrow(() -> new AssertionError("no response to " + id));
    }

    static List<Map<String, Object>> published(List<Map<String, Object>> messages) {
        return messages.stream().filter(m -> "textDocument/publishDiagnostics".equals(m.get("method"))).toList();
    }
}
