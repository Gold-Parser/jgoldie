package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The whole round trip: the client sends back the diagnostics it got, the server answers with fixes. */
class LspCodeActionRequestTest {

    private static final String TEXT = "\"Start Symbol\" = <Expr>\n<Expr> ::= 'a' ) \n";

    @Test
    void advertisesQuickFixes() {
        LspSession s = new LspSession();
        int id = s.request("initialize", Json.obj());
        Object kinds = Json.get(LspSession.responseTo(s.run(), id), "result", "capabilities", "codeActionProvider", "codeActionKinds");
        assertEquals(List.of("quickfix"), kinds);
    }

    @Test
    void answersWithFixesForThePublishedDiagnostics() {
        LspSession first = new LspSession();
        first.initialize();
        first.open(TEXT);
        Object diagnostics = Json.get(LspSession.published(first.run()).get(0), "params", "diagnostics");

        LspSession s = new LspSession();
        s.initialize();
        s.open(TEXT);
        Map<String, Object> params = LspSession.textDocumentPosition(1, 15);
        params.put("context", Json.obj("diagnostics", diagnostics));
        int id = s.request("textDocument/codeAction", params);
        List<?> actions = (List<?>) LspSession.responseTo(s.run(), id).get("result");
        assertEquals(1, actions.size());
        assertTrue(Json.string(actions.get(0), "title").startsWith("Remove"));
    }

    @Test
    void noDiagnosticsMeansNoActions() {
        LspSession s = new LspSession();
        s.initialize();
        s.open(TEXT);
        Map<String, Object> params = LspSession.textDocumentPosition(0, 0);
        params.put("context", Json.obj("diagnostics", List.of()));
        int id = s.request("textDocument/codeAction", params);
        assertEquals(List.of(), LspSession.responseTo(s.run(), id).get("result"));
    }
}
