package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class SemanticTokensEncodingTest {

    private static List<Integer> tokens(String text) {
        return new HighlightProvider().tokens(GrammarDocument.of(text));
    }

    @Test
    void usesFiveIntegersPerToken() {
        assertEquals(0, tokens("<A> ::= x\n").size() % 5);
    }

    @Test
    void firstTokenIsRelativeToTheStartOfTheFile() {
        List<Integer> t = tokens("  <A> ::= x\n");
        assertEquals(List.of(0, 2, 3), t.subList(0, 3));
    }

    @Test
    void sameLineTokenIsRelativeToThePreviousToken() {
        List<Integer> t = tokens("<A> ::= x\n");
        assertEquals(List.of(0, 4, 3), t.subList(5, 8)); // '::=' starts 4 after '<A>'
    }

    @Test
    void newLineTokenGivesTheLineDeltaAndAnAbsoluteCharacter() {
        List<Integer> t = tokens("<A> ::= x\n<B> ::= y\n");
        assertEquals(List.of(1, 0, 3), t.subList(15, 18));
    }

    @Test
    void positionsCountUtf16UnitsNotCodePoints() {
        // the emoji is two UTF-16 units, so <A> starts at 9, not 8
        assertEquals(List.of("0:0+8 comment", "0:9+3 type declaration"),
                SemanticFixtures.decode(tokens("!* \uD83D\uDE00 *! <A> ::= x\n")).subList(0, 2));
    }
}
