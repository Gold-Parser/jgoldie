package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class LspShutdownTest {

    @Test
    void shutdownReturnsNullAndExitGivesCodeZero() {
        LspSession s = new LspSession();
        s.initialize();
        int id = s.request("shutdown", null);
        s.notify("exit", null);
        Map<String, Object> r = LspSession.responseTo(s.run(), id);
        assertTrue(r.containsKey("result") && r.get("result") == null);
        assertEquals(0, s.exitCode);
    }

    @Test
    void exitWithoutShutdownGivesCodeOne() {
        LspSession s = new LspSession();
        s.initialize();
        s.notify("exit", null);
        s.run();
        assertEquals(1, s.exitCode);
    }

    @Test
    void endOfInputWithoutExitGivesCodeOne() {
        LspSession s = new LspSession();
        s.initialize();
        s.run();
        assertEquals(1, s.exitCode);
    }

    @Test
    void requestsAfterShutdownAreRefused() {
        LspSession s = new LspSession();
        s.initialize();
        s.request("shutdown", null);
        int id = s.request("textDocument/completion", LspSession.textDocumentPosition(0, 0));
        assertEquals(-32600, Json.integer(LspSession.responseTo(s.run(), id), 0, "error", "code"));
    }

    @Test
    void messagesAfterExitAreNotProcessed() {
        LspSession s = new LspSession();
        s.initialize();
        s.request("shutdown", null);
        s.notify("exit", null);
        int id = s.request("textDocument/completion", LspSession.textDocumentPosition(0, 0));
        long answered = s.run().stream().filter(m -> Long.valueOf(id).equals(m.get("id"))).count();
        assertEquals(0, answered);
    }
}
