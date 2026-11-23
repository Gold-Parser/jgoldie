package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LspSemanticTokensRequestTest {

    private static final String TEXT = "<A> ::= x\n<B> ::= y\n";

    private Map<String, Object> ask(String method, Map<String, Object> params) {
        LspSession s = new LspSession();
        s.initialize();
        s.open(TEXT);
        int id = s.request(method, params);
        return LspSession.responseTo(s.run(), id);
    }

    @Test
    void initializeAdvertisesTheLegendAndFullAndRange() {
        LspSession s = new LspSession();
        int id = s.request("initialize", Json.obj());
        Object provider = Json.get(LspSession.responseTo(s.run(), id), "result", "capabilities", "semanticTokensProvider");
        assertEquals(HighlightProvider.TOKEN_TYPES, Json.get(provider, "legend", "tokenTypes"));
        assertEquals(HighlightProvider.TOKEN_MODIFIERS, Json.get(provider, "legend", "tokenModifiers"));
        assertEquals(true, Json.get(provider, "full"));
        assertEquals(true, Json.get(provider, "range"));
    }

    @Test
    void fullReturnsTheTokensOfTheDocument() {
        Map<String, Object> params = Json.obj("textDocument", Json.obj("uri", LspFixtures.URI));
        List<?> data = (List<?>) Json.get(ask("textDocument/semanticTokens/full", params), "result", "data");
        assertEquals(30, data.size()); // two rules of three tokens
    }

    @Test
    void rangeReturnsOnlyTheTokensInTheRange() {
        Map<String, Object> params = Json.obj("textDocument", Json.obj("uri", LspFixtures.URI),
                "range", Json.obj("start", Json.obj("line", 1, "character", 0), "end", Json.obj("line", 2, "character", 0)));
        List<?> data = (List<?>) Json.get(ask("textDocument/semanticTokens/range", params), "result", "data");
        assertEquals(15, data.size());
    }

    @Test
    void unknownDocumentIsInvalidParams() {
        LspSession s = new LspSession();
        s.initialize();
        int id = s.request("textDocument/semanticTokens/full", Json.obj("textDocument", Json.obj("uri", "file:///none")));
        assertEquals(-32602, Json.integer(LspSession.responseTo(s.run(), id), 0, "error", "code"));
    }

    @Test
    void tokensFollowTheLatestTextAfterAChange() {
        LspSession s = new LspSession();
        s.initialize();
        s.open(TEXT);
        s.notify("textDocument/didChange", Json.obj("textDocument", Json.obj("uri", LspFixtures.URI, "version", 2),
                "contentChanges", List.of(Json.obj("text", "<A> ::= x\n"))));
        int id = s.request("textDocument/semanticTokens/full", Json.obj("textDocument", Json.obj("uri", LspFixtures.URI)));
        assertTrue(((List<?>) Json.get(LspSession.responseTo(s.run(), id), "result", "data")).size() == 15);
    }
}
