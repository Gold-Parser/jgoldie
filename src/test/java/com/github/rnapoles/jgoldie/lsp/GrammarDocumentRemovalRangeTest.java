package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class GrammarDocumentRemovalRangeTest {

    private static String without(String text, int definitionIndex) {
        GrammarDocument doc = GrammarDocument.of(text);
        int[] r = doc.removalRange(doc.definitions().get(definitionIndex));
        return text.substring(0, r[0]) + text.substring(r[1]);
    }

    @Test
    void removesTheWholeLine() {
        assertEquals("A = 'a'\nC = 'c'\n", without("A = 'a'\nB = 'b'\nC = 'c'\n", 1));
    }

    @Test
    void removesTheFollowingBlankLine() {
        assertEquals("A = 'a'\n\nC = 'c'\n", without("A = 'a'\n\nB = 'b'\n\nC = 'c'\n", 1));
    }

    @Test
    void keepsTheTextOfOtherThingsOnTheSameLine() {
        assertEquals("A = 'a'\n ! note\n", without("A = 'a'\nB = 'b' ! note\n", 1));
    }

    @Test
    void worksOnTheLastLineWithoutANewline() {
        assertEquals("A = 'a'\n", without("A = 'a'\nB = 'b'", 1));
    }
}
