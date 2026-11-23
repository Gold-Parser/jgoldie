package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;

class HighlightColorsPropertiesTest {

    private static HighlightColors parse(String text) throws IOException {
        return HighlightColors.parse(new StringReader(text));
    }

    @Test
    void defaultsHaveAColorForEveryCategoryAndNoWarnings() {
        HighlightColors d = HighlightColors.defaults();
        for (HighlightCategory c : HighlightCategory.values()) {
            assertTrue(d.look(c).color().matches("#[0-9A-F]{6}"), c.key());
        }
        assertTrue(d.warnings().isEmpty());
    }

    @Test
    void aColorEntryOverridesTheDefault() throws IOException {
        assertEquals("#112233", parse("nonterminal = #123\nset = #112233\n").look(HighlightCategory.SET).color());
        assertEquals("#112233", parse("nonterminal = #123\n").look(HighlightCategory.NONTERMINAL).color());
    }

    @Test
    void categoriesNotInTheFileKeepTheirDefaults() throws IOException {
        assertEquals(HighlightCategory.COMMENT.defaultColor(), parse("set = #000").look(HighlightCategory.COMMENT).color());
    }

    @Test
    void keysIgnoreCase() throws IOException {
        assertEquals("#000000", parse("BuiltinSet = #000").look(HighlightCategory.BUILTIN_SET).color());
    }

    @Test
    void styleEntryListsStylesInAFixedOrder() throws IOException {
        assertEquals(List.of("bold", "italic"), parse("operator.style = italic, bold").look(HighlightCategory.OPERATOR).styles());
    }

    @Test
    void emptyStyleMeansPlain() throws IOException {
        assertTrue(parse("comment.style =").look(HighlightCategory.COMMENT).styles().isEmpty());
    }

    @Test
    void hashCommentsAndBlankLinesAreIgnored() throws IOException {
        HighlightColors c = parse("# set = #111111\n\n! also a comment\nset = #222222\n");
        assertEquals("#222222", c.look(HighlightCategory.SET).color());
        assertTrue(c.warnings().isEmpty());
    }
}
