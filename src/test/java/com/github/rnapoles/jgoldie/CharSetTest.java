package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.model.CharSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class CharSetTest {

    @Test
    void buildsSortedMergedRangesFromCharacters() {
        CharSet set = CharSet.of("dcbaxz9");
        assertEquals(List.of(new CharSet.Range('9', '9'), new CharSet.Range('a', 'd'),
                new CharSet.Range('x', 'x'), new CharSet.Range('z', 'z')), set.ranges());
    }

    @Test
    void matchesOnlyMembers() {
        CharSet set = CharSet.of("0123456789");
        assertTrue(set.matches('0'));
        assertTrue(set.matches('9'));
        assertFalse(set.matches('a'));
        assertFalse(set.matches('/'));
        assertFalse(set.matches(':'));
    }

    @Test
    void mergesOverlappingAndAdjacentRanges() {
        CharSet set = CharSet.ofRanges(List.of(
                new CharSet.Range(10, 20), new CharSet.Range(5, 9), new CharSet.Range(15, 30)));
        assertEquals(List.of(new CharSet.Range(5, 30)), set.ranges());
    }

    @Test
    void roundTripsThroughRawChars() {
        String raw = "\t\n\u000b\f\r \u00a0";
        assertEquals(raw, CharSet.of(raw).toRawChars());
    }

    @Test
    void supportsSupplementaryCodePoints() {
        CharSet set = CharSet.of("\uD83D\uDE00");
        assertTrue(set.matches(0x1F600));
        assertFalse(set.matches(0x1F601));
    }

    @Test
    void emptySetMatchesNothing() {
        assertTrue(CharSet.EMPTY.isEmpty());
        assertFalse(CharSet.EMPTY.matches('a'));
        assertEquals(CharSet.EMPTY, CharSet.of(""));
    }

    @Test
    void equalityIsByContent() {
        assertEquals(CharSet.of("abc"), CharSet.of("cba"));
        assertEquals(CharSet.of("abc").hashCode(), CharSet.of("bca").hashCode());
    }

    @Test
    void rejectsInvalidRange() {
        assertThrows(IllegalArgumentException.class, () -> new CharSet.Range(5, 4));
    }

    @Test
    void unionCombinesSets() {
        assertEquals(CharSet.of("abcxyz"), CharSet.of("abc").union(CharSet.of("xyz")));
    }
}
