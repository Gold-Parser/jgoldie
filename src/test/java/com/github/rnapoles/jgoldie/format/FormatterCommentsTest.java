package com.github.rnapoles.jgoldie.format;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatterCommentsTest {

    private static String fmt(String text) {
        return new GrammarFormatter().format(text);
    }

    @Test
    void commentBetweenDefinitionsMovesToColumnZero() {
        assertEquals("<A> ::= x\n! about B\n<B> ::= y\n", fmt("<A> ::= x\n    ! about B\n<B> ::= y\n"));
    }

    @Test
    void trailingCommentFollowsTheCodeAfterTwoSpaces() {
        assertEquals("<A> ::= x  ! why\n", fmt("<A> ::= x      ! why\n"));
    }

    @Test
    void commentTextIsNotChanged() {
        assertEquals("! a   b\t c\n", fmt("   ! a   b\t c   \n"));
    }

    @Test
    void blockCommentsAreLeftExactlyAsWritten() {
        String text = "!*  keep\n     this   *!\n<A>   ::= x\n";
        assertEquals("!*  keep\n     this   *!\n<A> ::= x\n", fmt(text));
    }

    @Test
    void aLineWithABlockCommentIsLeftAlone() {
        assertEquals("<A>   ::=   x !* c *!\n", fmt("<A>   ::=   x !* c *!\n"));
    }

    @Test
    void commentInsideARuleIsKeptInsideIt() {
        assertEquals("<A> ::= x\n    ! mid\n     |  y\n", fmt("<A> ::= x\n! mid\n| y\n"));
    }
}
