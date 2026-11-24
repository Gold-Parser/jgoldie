package com.github.rnapoles.jgoldie.format;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatterAlignmentTest {

    private static String fmt(String text) {
        return new GrammarFormatter().format(text);
    }

    @Test
    void adjacentParametersAlignTheirEqualsSigns() {
        assertEquals("\"Name\"    = 'x'\n\"Version\" = '1'\n", fmt("\"Name\" = 'x'\n\"Version\" = '1'\n"));
    }

    @Test
    void adjacentTerminalsAlign() {
        assertEquals("A      = 'a'\nLonger = 'b'\n", fmt("A = 'a'\nLonger = 'b'\n"));
    }

    @Test
    void aBlankLineEndsAParameterGroup() {
        assertEquals("A = 'a'\n\nLonger = 'b'\n", fmt("A = 'a'\n\nLonger = 'b'\n"));
    }

    @Test
    void rulesAlignAcrossBlankLines() {
        assertEquals("<A>   ::= x\n\n<Bcd> ::= y\n", fmt("<A> ::= x\n\n<Bcd> ::= y\n"));
    }

    @Test
    void aCommentLineEndsARuleGroup() {
        assertEquals("<A> ::= x\n! note\n<Bcd> ::= y\n", fmt("<A> ::= x\n! note\n<Bcd> ::= y\n"));
    }

    @Test
    void differentKindsDoNotAlignWithEachOther() {
        assertEquals("{S} = {Digit}\nNumber = {S}+\n", fmt("{S} = {Digit}\nNumber = {S}+\n"));
    }
}
