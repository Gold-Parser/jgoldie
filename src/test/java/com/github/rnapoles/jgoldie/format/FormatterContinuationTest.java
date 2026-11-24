package com.github.rnapoles.jgoldie.format;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatterContinuationTest {

    private static String fmt(String text) {
        return new GrammarFormatter().format(text);
    }

    @Test
    void ruleAlternativesPutTheBarUnderTheMiddleOfTheOperator() {
        assertEquals("<A> ::= x\n     |  y\n", fmt("<A> ::= x\n| y\n"));
    }

    @Test
    void alternativeBodyLinesUpWithTheFirstBody() {
        assertEquals("<Long Name> ::= x\n             |  y\n", fmt("<Long Name> ::= x\n    | y\n"));
    }

    @Test
    void anEmptyAlternativeIsJustTheBar() {
        assertEquals("<A> ::= x\n     |\n", fmt("<A> ::= x\n  |\n"));
    }

    @Test
    void parameterContinuationPutsTheBarUnderTheEquals() {
        assertEquals("\"About\" = 'a'\n        | 'b'\n", fmt("\"About\" = 'a'\n   | 'b'\n"));
    }

    @Test
    void setContinuationWithPlusStaysAContinuation() {
        assertEquals("{S} = {A}\n    + {B}\n", fmt("{S} = {A}\n+ {B}\n"));
    }

    @Test
    void bodyOnTheLineAfterTheOperatorIsIndentedToTheBody() {
        assertEquals("<A> ::=\n        x y\n", fmt("<A> ::=\n  x   y\n"));
    }

    @Test
    void aTerminalBodyEndingInPlusDoesNotSwallowTheNextDefinition() {
        assertEquals("N = {Digit}+\n<A> ::= N\n", fmt("N = {Digit}+\n<A> ::= N\n"));
    }
}
