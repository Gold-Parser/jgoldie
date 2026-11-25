package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HoverCharCodeTest {

    @Test
    void decimalCodeNamesTheCharacter() {
        assertTrue(HoverFixtures.markdownAt("A = {#6|5}\n").contains("U+0041 `A`"));
    }

    @Test
    void hexadecimalCodeNamesTheCharacter() {
        assertTrue(HoverFixtures.markdownAt("A = {&4|1}\n").contains("U+0041 `A`"));
    }

    @Test
    void rangeNamesBothEnds() {
        String md = HoverFixtures.markdownAt("A = {#65 .|. &46}\n");
        assertTrue(md.contains("U+0041 `A` to U+0046 `F`"), md);
    }

    @Test
    void commaListNamesEachItem() {
        String md = HoverFixtures.markdownAt("A = {&09, &|20}\n");
        assertTrue(md.contains("U+0009, U+0020"), md);
    }

    @Test
    void controlCharactersAreShownAsCodeOnly() {
        assertEquals(false, HoverFixtures.markdownAt("A = {#1|0}\n").contains("`\n`"));
    }

    @Test
    void anInvalidCodeIsSaidToBeInvalid() {
        assertTrue(HoverFixtures.markdownAt("A = {#6|5x}\n").contains("Not a valid character code."));
    }

    @Test
    void aTooLargeNumberDoesNotCrash() {
        assertTrue(HoverFixtures.markdownAt("A = {#99999|99999999}\n").contains("Not a valid character code."));
    }
}
