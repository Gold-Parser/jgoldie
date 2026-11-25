package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QuickFixStartSymbolTest {

    private static List<Map<String, Object>> actions(String text) {
        List<Map<String, Object>> diagnostics = new DiagnosticsProvider().diagnose(text, "t.grm");
        return new CodeActionProvider().actions(GrammarDocument.of(text), LspFixtures.URI, diagnostics);
    }

    @Test
    void missingStartSymbolIsAddedAsTheFirstRule() {
        String text = "<A> ::= 'x'\n<B> ::= <A>\n";
        List<Map<String, Object>> actions = actions(text);
        assertEquals("Set the start symbol to '<A>'", actions.get(0).get("title"));
        assertEquals("\"Start Symbol\" = <A>\n\n<A> ::= 'x'\n<B> ::= <A>\n",
                LspEdits.apply(text, LspEdits.editsOf(actions.get(0))));
    }

    @Test
    void invalidStartSymbolIsReplacedByTheClosestRuleName() {
        String text = "\"Start Symbol\" = <Exr>\n<Expr> ::= 'a'\n";
        List<Map<String, Object>> actions = actions(text);
        assertEquals("\"Start Symbol\" = <Expr>\n<Expr> ::= 'a'\n", LspEdits.apply(text, LspEdits.editsOf(actions.get(0))));
    }

    @Test
    void invalidStartSymbolAlsoOffersTheFirstRule() {
        String text = "\"Start Symbol\" = <Nothing>\n<Expr> ::= 'a'\n";
        assertEquals("Set the start symbol to '<Expr>'", actions(text).get(0).get("title"));
    }

    @Test
    void noFixWhenThereAreNoRules() {
        assertEquals(0, actions("\"Name\" = 'x'\n").size());
    }
}
