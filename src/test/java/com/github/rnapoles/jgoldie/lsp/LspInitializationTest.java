package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LspInitializationTest {

    @Test
    void initializeAnswersWithTheServerCapabilities() {
        LspSession s = new LspSession();
        int id = s.request("initialize", Json.obj());
        Map<String, Object> r = LspSession.responseTo(s.run(), id);
        assertEquals(true, Json.get(r, "result", "capabilities", "definitionProvider"));
        assertEquals(true, Json.get(r, "result", "capabilities", "renameProvider", "prepareProvider"));
        assertNotNull(Json.get(r, "result", "capabilities", "completionProvider"));
        assertEquals("goldie-lsp", Json.string(r, "result", "serverInfo", "name"));
    }

    @Test
    void usesFullDocumentSync() {
        LspSession s = new LspSession();
        int id = s.request("initialize", Json.obj());
        assertEquals(1, Json.integer(LspSession.responseTo(s.run(), id), 0, "result", "capabilities", "textDocumentSync", "change"));
    }

    @Test
    void requestBeforeInitializeIsRefused() {
        LspSession s = new LspSession();
        int id = s.request("textDocument/completion", LspSession.textDocumentPosition(0, 0));
        assertEquals(-32002, Json.integer(LspSession.responseTo(s.run(), id), 0, "error", "code"));
    }

    @Test
    void initializingTwiceIsRefused() {
        LspSession s = new LspSession();
        s.request("initialize", Json.obj());
        int second = s.request("initialize", Json.obj());
        assertEquals(-32600, Json.integer(LspSession.responseTo(s.run(), second), 0, "error", "code"));
    }

    @Test
    void unknownRequestGetsMethodNotFound() {
        LspSession s = new LspSession();
        s.initialize();
        int id = s.request("textDocument/signatureHelp", LspSession.textDocumentPosition(0, 0));
        assertEquals(-32601, Json.integer(LspSession.responseTo(s.run(), id), 0, "error", "code"));
    }

    @Test
    void unknownNotificationIsIgnored() {
        LspSession s = new LspSession();
        s.initialize();
        s.notify("$/somethingNew", Json.obj());
        List<Map<String, Object>> out = s.run();
        assertNull(out.stream().filter(m -> m.containsKey("error")).findFirst().orElse(null));
    }
}
