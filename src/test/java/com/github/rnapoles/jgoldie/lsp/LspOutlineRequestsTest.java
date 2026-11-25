package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LspOutlineRequestsTest {

    @Test
    void advertisesBothSymbolProviders() {
        LspSession s = new LspSession();
        int id = s.request("initialize", Json.obj());
        Object caps = Json.get(LspSession.responseTo(s.run(), id), "result", "capabilities");
        assertEquals(true, Json.get(caps, "documentSymbolProvider"));
        assertEquals(true, Json.get(caps, "workspaceSymbolProvider"));
    }

    @Test
    void documentSymbolReturnsTheOutline() {
        LspSession s = new LspSession();
        s.initialize();
        s.open(LspFixtures.SAMPLE);
        int id = s.request("textDocument/documentSymbol", Json.obj("textDocument", Json.obj("uri", LspFixtures.URI)));
        assertEquals(5, ((List<?>) LspSession.responseTo(s.run(), id).get("result")).size());
    }

    @Test
    void workspaceSymbolSearchesTheOpenDocuments() {
        LspSession s = new LspSession();
        s.initialize();
        s.open(LspFixtures.SAMPLE);
        int id = s.request("workspace/symbol", Map.of("query", "term"));
        List<?> result = (List<?>) LspSession.responseTo(s.run(), id).get("result");
        assertEquals(1, result.size());
        assertEquals(LspFixtures.URI, Json.string(result.get(0), "location", "uri"));
    }
}
