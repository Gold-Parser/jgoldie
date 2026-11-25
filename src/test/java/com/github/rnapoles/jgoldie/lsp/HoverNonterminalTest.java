package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HoverNonterminalTest {

    private static final String TEXT = "\"Start Symbol\" = <Expr>\nNumber = {Digit}+\n"
            + "<Expr> ::= <Expr> '+' <Te|rm>\n         | <Term>\n<Term> ::= Number\n";

    @Test
    void showsTheRulesAsWritten() {
        String md = HoverFixtures.markdownAt(TEXT);
        assertTrue(md.contains("**Nonterminal** `<Term>`"), md);
        assertTrue(md.contains("<Term> ::= Number"), md);
    }

    @Test
    void countsTheUses() {
        assertTrue(HoverFixtures.markdownAt(TEXT).contains("Used 2 times."));
    }

    @Test
    void showsAllRuleStatementsOfANonterminalWithSeveralRules() {
        String md = HoverFixtures.markdownAt("<A| ::= 'x'\n<A> ::= 'y'\n".replace("<A|", "<A|>"));
        assertTrue(md.contains("<A> ::= 'x'") && md.contains("<A> ::= 'y'"), md);
    }

    @Test
    void addsFirstAndFollowWhenTheGrammarCompiled() {
        String md = HoverFixtures.markdownAt(TEXT, true);
        assertTrue(md.contains("**First:** `Number`"), md);
        assertTrue(md.contains("**Follow:** `'+'`, *end of input*"), md);
    }

    @Test
    void leavesThemOutWhenItDidNot() {
        assertTrue(!HoverFixtures.markdownAt(TEXT, false).contains("First"));
    }

    @Test
    void sayssoWhenTheNameIsNotDefined() {
        assertTrue(HoverFixtures.markdownAt("<A> ::= <Mi|ssing>\n").contains("Not defined in this file."));
    }

    @Test
    void noteWhenTheRuleCanBeEmpty() {
        String md = HoverFixtures.markdownAt("\"Start Symbol\" = <S>\n<S> ::= <L| 'b'\n<L> ::= <L> 'a' |\n"
                .replace("<L|", "<L|>"), true);
        assertEquals(true, md.contains("(can be empty)"), md);
    }
}
