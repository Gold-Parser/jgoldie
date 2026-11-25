package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class SimilarityTest {

    @Test
    void distanceCountsInsertionsDeletionsAndSubstitutions() {
        assertEquals(1, Similarity.distance("expr", "exp"));
        assertEquals(0, Similarity.distance("same", "same"));
        assertEquals(3, Similarity.distance("kitten", "sitting"));
    }

    @Test
    void closestOrdersByDistanceThenName() {
        assertEquals(List.of("Expr", "Exprss"), Similarity.closest("Exprs", List.of("Exprss", "Expr", "Other"), 3));
    }

    @Test
    void ignoresCaseAndTheSameName() {
        assertEquals(List.of(), Similarity.closest("expr", List.of("EXPR"), 3));
    }

    @Test
    void respectsTheLimit() {
        assertEquals(1, Similarity.closest("abc", List.of("abd", "abe", "abf"), 1).size());
    }

    @Test
    void shortNamesAllowOneEditOnly() {
        assertEquals(List.of(), Similarity.closest("ab", List.of("xyz"), 3));
    }
}
