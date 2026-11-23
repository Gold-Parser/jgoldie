package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

class HighlightColorsWarningsTest {

    private static HighlightColors parse(String text) throws IOException {
        return HighlightColors.parse(new StringReader(text));
    }

    @Test
    void badColorIsReportedAndTheDefaultIsKept() throws IOException {
        HighlightColors c = parse("set = blue\n");
        assertEquals(1, c.warnings().size());
        assertTrue(c.warnings().get(0).contains("Bad colour 'blue' for 'set'"), c.warnings().toString());
        assertEquals(HighlightCategory.SET.defaultColor(), c.look(HighlightCategory.SET).color());
    }

    @Test
    void unknownCategoryIsReportedWithTheValidOnes() throws IOException {
        HighlightColors c = parse("nonterminl = #000\n");
        assertTrue(c.warnings().get(0).contains("Unknown entry 'nonterminl'") && c.warnings().get(0).contains("nonterminal"));
    }

    @Test
    void badStyleIsReportedAndTheDefaultIsKept() throws IOException {
        HighlightColors c = parse("comment.style = shiny\n");
        assertEquals(1, c.warnings().size());
        assertEquals(java.util.List.of("italic"), c.look(HighlightCategory.COMMENT).styles());
    }

    @Test
    void oneBadLineDoesNotStopTheOthers() throws IOException {
        HighlightColors c = parse("set = nope\nterminal = #010203\n");
        assertEquals("#010203", c.look(HighlightCategory.TERMINAL).color());
    }
}
