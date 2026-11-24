package com.github.rnapoles.jgoldie.format;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatterSpacingTest {

    private static String fmt(String text) {
        return new GrammarFormatter().format(text);
    }

    @Test
    void ruleTokensAreSeparatedByOneSpace() {
        assertEquals("<A> ::= <B> 'x' Number\n", fmt("<A>   ::=   <B>'x'    Number\n"));
    }

    @Test
    void terminalBodyKeepsTokensThatTouchTogether() {
        assertEquals("N = '-'?({Digit}+)\n", fmt("N='-'?({Digit}+)\n"));
    }

    @Test
    void terminalBodyTurnsAnyGapIntoOneSpace() {
        assertEquals("N = {Digit}+ '.' {Digit}+\n", fmt("N =   {Digit}+\t'.'    {Digit}+\n"));
    }

    @Test
    void setOperatorsKeepTheirSpacing() {
        assertEquals("{S} = {Digit} + [ab] - {X}\n", fmt("{S}={Digit}   +  [ab]  -   {X}\n"));
    }

    @Test
    void multiWordTerminalNameHasSingleSpaces() {
        assertEquals("Comment Line = '!'\n", fmt("Comment    Line='!'\n"));
    }

    @Test
    void parameterValueKeepsItsText() {
        assertEquals("\"Name\" = 'My  Lang'\n", fmt("\"Name\"='My  Lang'\n"));
    }

    @Test
    void trailingWhiteSpaceIsRemoved() {
        assertEquals("<A> ::= x\n", fmt("<A> ::= x   \t\n"));
    }
}
