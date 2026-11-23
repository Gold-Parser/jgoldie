package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class HighlightColorsNormalizingTest {

    @Test
    void expandsShortHexToSixDigits() {
        assertEquals("#AABBCC", HighlightColors.normalize("#abc"));
    }

    @Test
    void keepsSixDigitsUpperCased() {
        assertEquals("#1565C0", HighlightColors.normalize("#1565c0"));
    }

    @Test
    void keepsAnAlphaChannel() {
        assertEquals("#11223344", HighlightColors.normalize("#11223344"));
    }

    @Test
    void acceptsAMissingHash() {
        assertEquals("#FF0000", HighlightColors.normalize("ff0000"));
    }

    @Test
    void rejectsNonHexTextAndWrongLengths() {
        assertNull(HighlightColors.normalize("red"));
        assertNull(HighlightColors.normalize("#12345"));
        assertNull(HighlightColors.normalize("#GGGGGG"));
    }
}
