package com.github.rnapoles.jgoldie.format;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatterLeavesUnknownTextAloneTest {

    private static String fmt(String text) {
        return new GrammarFormatter().format(text);
    }

    @Test
    void aLexicalErrorLeavesThatDefinitionAsItIs() {
        assertEquals("<A>   ::=   @@  x\n<B> ::= y\n", fmt("<A>   ::=   @@  x   \n<B>   ::=  y\n"));
    }

    @Test
    void aDefinitionWithoutAnOperatorIsLeftAsItIs() {
        assertEquals("<A>   x\n", fmt("<A>   x   \n"));
    }

    @Test
    void aHeadAndOperatorOnDifferentLinesAreLeftAsTheyAre() {
        assertEquals("<A>\n  ::=   x\n", fmt("<A>\n  ::=   x\n"));
    }

    @Test
    void undefinedNamesDoNotMatterBecauseNothingIsResolved() {
        assertEquals("<A> ::= <Nope>\n", fmt("<A>   ::=   <Nope>\n"));
    }
}
