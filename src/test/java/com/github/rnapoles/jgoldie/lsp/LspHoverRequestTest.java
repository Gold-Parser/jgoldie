package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LspHoverRequestTest {

    @Test
    void advertisesHover() {
        LspSession s = new LspSession();
        int id = s.request("initialize", Json.obj());
        assertEquals(true, Json.get(LspSession.responseTo(s.run(), id), "result", "capabilities", "hoverProvider"));
    }

    @Test
    void returnsMarkdownWithFirstAndFollowAfterTheDiagnosticsCompiled() {
        LspSession s = new LspSession();
        s.initialize();
        s.open(LspFixtures.SAMPLE);
        int id = s.request("textDocument/hover", LspSession.textDocumentPosition(5, 2)); // <Term>
        var r = LspSession.responseTo(s.run(), id);
        assertEquals("markdown", Json.string(r, "result", "contents", "kind"));
        assertTrue(Json.string(r, "result", "contents", "value").contains("**First:**"), r.toString());
        assertEquals(5, Json.integer(r, -1, "result", "range", "start", "line"));
    }

    @Test
    void returnsNullWhereThereIsNothing() {
        LspSession s = new LspSession();
        s.initialize();
        s.open(LspFixtures.SAMPLE);
        int id = s.request("textDocument/hover", LspSession.textDocumentPosition(3, 19)); // inside '+'
        var r = LspSession.responseTo(s.run(), id);
        assertTrue(r.containsKey("result") && r.get("result") == null);
    }
}
