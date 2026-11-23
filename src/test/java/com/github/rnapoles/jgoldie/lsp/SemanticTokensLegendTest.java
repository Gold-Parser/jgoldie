package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class SemanticTokensLegendTest {

    @Test
    void everyCategoryTypeIsInTheLegend() {
        for (HighlightCategory c : HighlightCategory.values()) {
            assertTrue(HighlightProvider.TOKEN_TYPES.contains(c.tokenType()), c.key());
        }
    }

    @Test
    void legendTypesAreUnique() {
        assertEquals(HighlightProvider.TOKEN_TYPES.size(), new HashSet<>(HighlightProvider.TOKEN_TYPES).size());
    }

    @Test
    void everyCategoryModifierIsInTheLegend() {
        for (HighlightCategory c : HighlightCategory.values()) {
            assertTrue(c.modifier() == null || HighlightProvider.TOKEN_MODIFIERS.contains(c.modifier()), c.key());
        }
    }

    @Test
    void noTwoCategoriesShareATypeAndModifier() {
        var seen = new HashSet<String>();
        for (HighlightCategory c : HighlightCategory.values()) {
            assertTrue(seen.add(c.tokenType() + ":" + c.modifier()), c.key());
        }
    }
}
