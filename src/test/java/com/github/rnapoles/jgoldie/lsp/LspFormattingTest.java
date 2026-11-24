package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LspFormattingTest {

    private static Map<String, Object> format(String text) {
        LspSession s = new LspSession();
        s.initialize();
        s.open(text);
        int id = s.request("textDocument/formatting", Json.obj("textDocument", Json.obj("uri", LspFixtures.URI),
                "options", Json.obj("tabSize", 4, "insertSpaces", true)));
        return LspSession.responseTo(s.run(), id);
    }

    @Test
    void isAdvertisedAsACapability() {
        LspSession s = new LspSession();
        int id = s.request("initialize", Json.obj());
        assertEquals(true, Json.get(LspSession.responseTo(s.run(), id), "result", "capabilities", "documentFormattingProvider"));
    }

    @Test
    void returnsOneEditForTheWholeDocument() {
        List<?> edits = (List<?>) format("<A>   ::=   x\n").get("result");
        assertEquals(1, edits.size());
        assertEquals("<A> ::= x\n", Json.string(edits.get(0), "newText"));
        assertEquals(0, Json.integer(edits.get(0), -1, "range", "start", "line"));
        assertEquals(1, Json.integer(edits.get(0), -1, "range", "end", "line"));
    }

    @Test
    void returnsNoEditsForAFormattedDocument() {
        assertTrue(((List<?>) format("<A> ::= x\n").get("result")).isEmpty());
    }

    @Test
    void formatsADocumentThatHasSyntaxErrors() {
        List<?> edits = (List<?>) format("<A>   ::=   <Missing>\n").get("result");
        assertEquals("<A> ::= <Missing>\n", Json.string(edits.get(0), "newText"));
    }
}
