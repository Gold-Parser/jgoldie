package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QuickFixLintRemovalTest {

    private static List<Map<String, Object>> actions(String text) {
        List<Map<String, Object>> diagnostics = new DiagnosticsProvider().diagnose(text, "t.grm");
        return new CodeActionProvider().actions(GrammarDocument.of(text), LspFixtures.URI, diagnostics);
    }

    @Test
    void removesAnUnusedTerminalWithItsLine() {
        String text = "\"Start Symbol\" = <A>\nX = 'x'\nY = 'y'\n<A> ::= X\n";
        List<Map<String, Object>> actions = actions(text);
        assertEquals("Remove the terminal 'Y'", actions.get(0).get("title"));
        assertEquals("\"Start Symbol\" = <A>\nX = 'x'\n<A> ::= X\n", LspEdits.apply(text, LspEdits.editsOf(actions.get(0))));
    }

    @Test
    void removesAnUnreachableRuleWithAllItsAlternativeLines() {
        String text = "\"Start Symbol\" = <A>\nX = 'x'\n<A> ::= X\n<Z> ::= X\n    | X X\n";
        List<Map<String, Object>> actions = actions(text);
        assertEquals("Remove the rules of '<Z>'", actions.get(0).get("title"));
        assertEquals("\"Start Symbol\" = <A>\nX = 'x'\n<A> ::= X\n", LspEdits.apply(text, LspEdits.editsOf(actions.get(0))));
    }

    @Test
    void removesTheBlankLineThatSeparatedTheDefinition() {
        String text = "\"Start Symbol\" = <A>\nX = 'x'\n\nY = 'y'\n\n<A> ::= X\n";
        assertEquals("\"Start Symbol\" = <A>\nX = 'x'\n\n<A> ::= X\n",
                LspEdits.apply(text, LspEdits.editsOf(actions(text).get(0))));
    }

    @Test
    void removesOnlyTheTextWhenOtherThingsShareTheLine() {
        String text = "\"Start Symbol\" = <A>\nX = 'x'\n<A> ::= X\nY = 'y' ! keep me\n";
        assertEquals("\"Start Symbol\" = <A>\nX = 'x'\n<A> ::= X\n ! keep me\n",
                LspEdits.apply(text, LspEdits.editsOf(actions(text).get(0))));
    }
}
