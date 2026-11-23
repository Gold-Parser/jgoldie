package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class SemanticTokensRangeTest {

    private static final String TEXT = "<A> ::= x\n<B> ::= y\n<C> ::= z\n";

    private static List<String> range(int from, int to) {
        GrammarDocument doc = GrammarDocument.of(TEXT);
        return SemanticFixtures.decode(new HighlightProvider().tokens(doc, from, to));
    }

    @Test
    void returnsOnlyTheTokensOfTheRange() {
        assertEquals(List.of("1:0+3 type declaration", "1:4+3 operator", "1:8+1 variable"), range(10, 20));
    }

    @Test
    void firstTokenOfARangeIsRelativeToTheStartOfTheFile() {
        assertEquals(1, (int) new HighlightProvider().tokens(GrammarDocument.of(TEXT), 10, 20).get(0));
    }

    @Test
    void includesATokenThatOnlyPartlyOverlapsTheRange() {
        assertEquals("1:0+3 type declaration", range(11, 12).get(0));
    }

    @Test
    void emptyRangeHasNoTokens() {
        assertEquals(List.of(), range(0, 0));
    }
}
