package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** One request of each feature through the whole server, to check the wiring (the logic has its own tests). */
class LspFeatureRequestsTest {

    private static final String TEXT = "<A> ::= x\n<B> ::= <A>\n";

    private Map<String, Object> ask(String method, Map<String, Object> params) {
        LspSession s = new LspSession();
        s.initialize();
        s.open(TEXT);
        int id = s.request(method, params);
        return LspSession.responseTo(s.run(), id);
    }

    @Test
    void definitionReturnsLocations() {
        Map<String, Object> r = ask("textDocument/definition", LspSession.textDocumentPosition(1, 10));
        List<?> locations = (List<?>) r.get("result");
        assertEquals(1, locations.size());
        assertEquals(0, Json.integer(locations.get(0), -1, "range", "start", "line"));
    }

    @Test
    void referencesHonoursIncludeDeclaration() {
        Map<String, Object> params = LspSession.textDocumentPosition(1, 10);
        params.put("context", Json.obj("includeDeclaration", true));
        assertEquals(2, ((List<?>) ask("textDocument/references", params).get("result")).size());
    }

    @Test
    void renameReturnsAWorkspaceEdit() {
        Map<String, Object> params = LspSession.textDocumentPosition(1, 10);
        params.put("newName", "Z");
        Object edits = Json.get(ask("textDocument/rename", params), "result", "changes", LspFixtures.URI);
        assertEquals(2, ((List<?>) edits).size());
    }

    @Test
    void invalidRenameIsAnErrorResponseWithAMessage() {
        Map<String, Object> params = LspSession.textDocumentPosition(1, 10);
        params.put("newName", "B");
        Map<String, Object> r = ask("textDocument/rename", params);
        assertTrue(Json.string(r, "error", "message").contains("already defined"), r.toString());
    }

    @Test
    void prepareRenameReturnsThePlaceholder() {
        assertEquals("A", Json.string(ask("textDocument/prepareRename", LspSession.textDocumentPosition(1, 10)),
                "result", "placeholder"));
    }

    @Test
    void completionReturnsItems() {
        Map<String, Object> r = ask("textDocument/completion", LspSession.textDocumentPosition(1, 9));
        assertTrue(!((List<?>) Json.get(r, "result", "items")).isEmpty());
    }

    @Test
    void unknownDocumentIsInvalidParams() {
        LspSession s = new LspSession();
        s.initialize();
        int id = s.request("textDocument/definition", LspSession.textDocumentPosition(0, 0));
        assertEquals(-32602, Json.integer(LspSession.responseTo(s.run(), id), 0, "error", "code"));
    }
}
