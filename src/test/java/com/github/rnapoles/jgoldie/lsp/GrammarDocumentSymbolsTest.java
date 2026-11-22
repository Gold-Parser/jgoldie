package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Kind;
import org.junit.jupiter.api.Test;

class GrammarDocumentSymbolsTest {

    private final GrammarDocument doc = GrammarDocument.of(LspFixtures.SAMPLE);

    private long count(Kind kind, String name, boolean definition) {
        return doc.symbols().stream()
                .filter(s -> s.kind() == kind && s.name().equals(name) && s.definition() == definition).count();
    }

    @Test
    void findsNonterminalDefinitionsAcrossAlternativeLines() {
        assertEquals(1, count(Kind.NONTERMINAL, "Expr", true));
        assertEquals(1, count(Kind.NONTERMINAL, "Term", true));
    }

    @Test
    void findsNonterminalUses() {
        assertEquals(2, count(Kind.NONTERMINAL, "Term", false));
        assertEquals(2, count(Kind.NONTERMINAL, "Expr", false)); // rule body and "Start Symbol"
    }

    @Test
    void findsSetDefinitionAndUse() {
        assertEquals(1, count(Kind.SET, "Digit Set", true));
        assertEquals(1, count(Kind.SET, "Digit Set", false));
    }

    @Test
    void findsTerminalDefinitionAndUseInRuleBody() {
        assertEquals(1, count(Kind.TERMINAL, "Number", true));
        assertEquals(1, count(Kind.TERMINAL, "Number", false));
    }

    @Test
    void quotedLiteralsAreNotTerminalNames() {
        assertTrue(doc.symbols().stream().noneMatch(s -> s.name().contains("+")));
    }

    @Test
    void namesIgnoreCaseWhenMatchingOccurrences() {
        GrammarDocument d = GrammarDocument.of("<A> ::= x\n<B> ::= <a>\n");
        var def = d.symbols().get(0);
        assertEquals(2, d.occurrencesOf(def).size());
    }
}
