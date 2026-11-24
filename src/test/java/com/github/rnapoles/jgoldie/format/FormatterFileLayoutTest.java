package com.github.rnapoles.jgoldie.format;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatterFileLayoutTest {

    private static String fmt(String text) {
        return new GrammarFormatter().format(text);
    }

    @Test
    void severalBlankLinesBecomeOne() {
        assertEquals("<A> ::= x\n\n<B> ::= y\n", fmt("<A> ::= x\n\n\n\n<B> ::= y\n"));
    }

    @Test
    void leadingAndTrailingBlankLinesAreRemoved() {
        assertEquals("<A> ::= x\n", fmt("\n\n<A> ::= x\n\n\n"));
    }

    @Test
    void missingFinalLineBreakIsAdded() {
        assertEquals("<A> ::= x\n", fmt("<A> ::= x"));
    }

    @Test
    void emptyAndBlankFilesStayEmpty() {
        assertEquals("", fmt(""));
        assertEquals("", fmt(" \n\n"));
    }

    @Test
    void crlfFilesKeepCrlf() {
        assertEquals("<A> ::= x\r\n<B> ::= y\r\n", fmt("<A> ::= x\r\n<B>::= y\r\n"));
    }

    @Test
    void anExplicitLineBreakStyleOverridesTheFilesOwn() {
        assertEquals("<A> ::= x\r\n", new GrammarFormatter().format("<A> ::= x\n", "\r\n"));
    }
}
