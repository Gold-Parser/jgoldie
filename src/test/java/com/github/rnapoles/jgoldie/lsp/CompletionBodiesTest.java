package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.lsp.LspFixtures.Cursor;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CompletionBodiesTest {

    private final CompletionProvider provider = new CompletionProvider();

    private List<String> labels(String marked) {
        return labels(marked, '|');
    }

    private List<String> labels(String marked, char marker) {
        Cursor c = LspFixtures.cursor(marked, marker);
        Map<String, Object> r = provider.complete(LspFixtures.analyse(c), c.offset());
        return LspFixtures.labels(r);
    }

    @Test
    void ruleBodyOffersNonterminalsAndTerminals() {
        List<String> l = labels("N = {Digit}+\n<A> ::= x\n<B> ::= |\n");
        assertTrue(l.contains("<A>") && l.contains("N"), l.toString());
    }

    @Test
    void ruleBodyAfterABarOnTheNextLineStillOffersSymbols() {
        assertTrue(labels("N = {Digit}+\n<A> ::= N\n    | §\n", '§').contains("N"));
    }

    @Test
    void terminalBodyOffersSetsNotNonterminals() {
        List<String> l = labels("<A> ::= x\nN = |\n");
        assertTrue(l.contains("{Digit}") && !l.contains("<A>"), l.toString());
    }

    @Test
    void setBodyOffersSetsAndOperators() {
        List<String> l = labels("{S} = {Digit} |\n");
        assertTrue(l.contains("{Letter}") && l.contains("+") && l.contains("-"), l.toString());
    }

    @Test
    void startSymbolParameterOffersNonterminals() {
        assertTrue(labels("<A> ::= x\n\"Start Symbol\" = |\n").contains("<A>"));
    }

    @Test
    void caseSensitiveParameterOffersTrueAndFalse() {
        List<String> l = labels("\"Case Sensitive\" = |\n");
        assertTrue(l.contains("True") && l.contains("False"), l.toString());
    }

    @Test
    void afterANonterminalNameOffersTheRuleOperator() {
        assertTrue(labels("<A> |\n").contains("::="));
    }

    @Test
    void reservedTerminalsAreNotOfferedInRules() {
        assertFalse(labels("Whitespace = {Space}+\n<A> ::= |\n").contains("Whitespace"));
    }
}
