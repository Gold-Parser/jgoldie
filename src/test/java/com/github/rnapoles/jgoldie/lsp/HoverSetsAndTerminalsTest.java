package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HoverSetsAndTerminalsTest {

    @Test
    void userSetShowsItsDefinition() {
        String md = HoverFixtures.markdownAt("{Hexa} = {Digit} + [abcdef]\nN = {Hex|a}+\n");
        assertTrue(md.contains("**Set** `{Hexa}`") && md.contains("{Hexa} = {Digit} + [abcdef]"), md);
    }

    @Test
    void builtInSetShowsItsCharacters() {
        String md = HoverFixtures.markdownAt("N = {Dig|it}+\n");
        assertTrue(md.contains("**Built-in set** `{Digit}`"), md);
        assertTrue(md.contains("10 characters: U+0030 `0`–U+0039 `9`"), md);
    }

    @Test
    void terminalShowsItsDefinitionAndUses() {
        String md = HoverFixtures.markdownAt("Num|ber = {Digit}+\n<A> ::= Number | Number Number\n");
        assertTrue(md.contains("**Terminal** `Number`") && md.contains("Number = {Digit}+"), md);
        assertTrue(md.contains("Used 3 times."), md);
    }

    @Test
    void aQuotedLiteralHasNoHover() {
        assertEquals(null, HoverFixtures.markdownAt("<A> ::= '|+'\n"));
    }

    @Test
    void whitespaceHasNoHover() {
        assertEquals(null, HoverFixtures.markdownAt("<A> ::= 'x' |\n"));
    }
}
