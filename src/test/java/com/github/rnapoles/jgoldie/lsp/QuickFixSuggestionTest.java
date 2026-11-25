package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Applying the repair the compiler suggests for a syntax error. */
class QuickFixSuggestionTest {

    private static final String TEXT = "\"Start Symbol\" = <Expr>\n<Expr> ::= 'a' ) \n";

    private static List<Map<String, Object>> actions(String text) {
        List<Map<String, Object>> diagnostics = new DiagnosticsProvider().diagnose(text, "t.grm");
        return new CodeActionProvider().actions(GrammarDocument.of(text), LspFixtures.URI, diagnostics);
    }

    @Test
    void offersTheSuggestionAsTheOnePreferredFix() {
        List<Map<String, Object>> actions = actions(TEXT);
        assertEquals(1, actions.size());
        assertEquals("Remove `)`", actions.get(0).get("title"));
        assertEquals(true, actions.get(0).get("isPreferred"));
        assertEquals("quickfix", actions.get(0).get("kind"));
    }

    @Test
    void applyingTheFixRemovesTheOffendingToken() {
        String fixed = LspEdits.apply(TEXT, LspEdits.editsOf(actions(TEXT).get(0)));
        assertEquals("\"Start Symbol\" = <Expr>\n<Expr> ::= 'a'  \n", fixed);
    }

    @Test
    void theFixedTextCompilesWithoutErrors() {
        String fixed = LspEdits.apply(TEXT, LspEdits.editsOf(actions(TEXT).get(0)));
        assertTrue(new DiagnosticsProvider().diagnose(fixed, "t.grm").isEmpty());
    }

    @Test
    void theActionNamesTheDiagnosticItFixes() {
        assertEquals("unexpected-token", Json.string(((List<?>) actions(TEXT).get(0).get("diagnostics")).get(0), "code"));
    }

    @Test
    void ignoresDiagnosticsThatDoNotComeFromGoldie() {
        Map<String, Object> foreign = Json.obj("source", "other", "code", "grammar", "message", "x",
                "range", Json.obj("start", Json.obj("line", 0, "character", 0), "end", Json.obj("line", 0, "character", 1)));
        assertTrue(new CodeActionProvider().actions(GrammarDocument.of(TEXT), LspFixtures.URI, List.of(foreign)).isEmpty());
    }
}
