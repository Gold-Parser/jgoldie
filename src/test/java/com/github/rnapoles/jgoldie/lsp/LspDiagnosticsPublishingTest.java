package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LspDiagnosticsPublishingTest {

    private static List<?> diagnosticsOf(Map<String, Object> publish) {
        return (List<?>) Json.get(publish, "params", "diagnostics");
    }

    @Test
    void didOpenPublishesTheDiagnosticsOfTheText() {
        LspSession s = new LspSession();
        s.initialize();
        s.open("<A> ::= <Missing>\n");
        List<Map<String, Object>> published = LspSession.published(s.run());
        assertEquals(1, published.size());
        assertTrue(!diagnosticsOf(published.get(0)).isEmpty());
        assertEquals(LspFixtures.URI, Json.string(published.get(0), "params", "uri"));
    }

    @Test
    void validTextPublishesAnEmptyList() {
        LspSession s = new LspSession();
        s.initialize();
        s.open(LspFixtures.SAMPLE);
        assertTrue(diagnosticsOf(LspSession.published(s.run()).get(0)).isEmpty());
    }

    @Test
    void aFixingChangePublishesAnEmptyListWithTheNewVersion() {
        LspSession s = new LspSession();
        s.initialize();
        s.open("<A> ::= <Missing>\n");
        s.notify("textDocument/didChange", Json.obj("textDocument", Json.obj("uri", LspFixtures.URI, "version", 2),
                "contentChanges", List.of(Json.obj("text", LspFixtures.SAMPLE))));
        List<Map<String, Object>> published = LspSession.published(s.run());
        Map<String, Object> last = published.get(published.size() - 1);
        assertEquals(2, Json.integer(last, 0, "params", "version"));
        assertTrue(diagnosticsOf(last).isEmpty());
    }

    @Test
    void burstOfChangesIsCompiledOnce() {
        LspSession s = new LspSession();
        s.initialize();
        s.open(LspFixtures.SAMPLE);
        for (int v = 2; v <= 4; v++) {
            s.notify("textDocument/didChange", Json.obj("textDocument", Json.obj("uri", LspFixtures.URI, "version", v),
                    "contentChanges", List.of(Json.obj("text", LspFixtures.SAMPLE))));
        }
        // one for the open (flushed before the first change? no: open is flushed when the next non-change arrives or input ends)
        assertEquals(1, LspSession.published(s.run()).size());
    }

    @Test
    void closingADocumentClearsItsDiagnostics() {
        LspSession s = new LspSession();
        s.initialize();
        s.open("<A> ::= <Missing>\n");
        s.notify("textDocument/didClose", Json.obj("textDocument", Json.obj("uri", LspFixtures.URI)));
        List<Map<String, Object>> published = LspSession.published(s.run());
        assertTrue(diagnosticsOf(published.get(published.size() - 1)).isEmpty());
    }
}
