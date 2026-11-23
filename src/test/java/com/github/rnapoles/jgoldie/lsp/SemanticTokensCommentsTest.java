package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class SemanticTokensCommentsTest {

    @Test
    void lineCommentRunsToTheEndOfTheLine() {
        assertEquals(List.of("0:0+3 type declaration", "0:4+3 operator", "0:8+1 variable", "0:10+7 comment"),
                SemanticFixtures.highlight("<A> ::= x ! hello\n"));
    }

    @Test
    void namesInsideACommentAreNotHighlightedAsNames() {
        assertEquals(List.of("0:0+9 comment"), SemanticFixtures.highlight("! <A> {B}\n"));
    }

    @Test
    void blockCommentOverSeveralLinesIsOneTokenPerLine() {
        assertEquals(List.of("0:0+5 comment", "1:0+4 comment", "2:0+2 comment"),
                SemanticFixtures.highlight("!* ab\n <A>\n*!\n"));
    }

    @Test
    void codeAfterABlockCommentIsHighlightedAgain() {
        List<String> t = SemanticFixtures.highlight("!* c *! <A> ::= x\n");
        assertEquals("0:0+7 comment", t.get(0));
        assertEquals("0:8+3 type declaration", t.get(1));
    }

    @Test
    void crLfLineEndingsAreNotPartOfACommentToken() {
        assertEquals(List.of("0:0+4 comment", "1:0+4 comment"), SemanticFixtures.highlight("!* a\r\nb *!\r\n"));
    }
}
