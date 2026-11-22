package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PositionsTest {

    @Test
    void convertsOffsetToLineAndCharacter() {
        assertEquals(Json.obj("line", 1, "character", 2), new Positions("ab\ncde").position(5));
    }

    @Test
    void convertsPositionBackToOffset() {
        assertEquals(5, new Positions("ab\ncde").offset(1, 2));
    }

    @Test
    void treatsCrLfAsOneLineBreak() {
        Positions p = new Positions("a\r\nb");
        assertEquals(2, p.lineCount());
        assertEquals(3, p.offset(1, 0));
    }

    @Test
    void clampsPositionsPastTheEnd() {
        assertEquals(3, new Positions("abc").offset(9, 9));
    }

    @Test
    void countsUtf16UnitsForCharactersOutsideTheBasicPlane() {
        assertEquals(Json.obj("line", 0, "character", 3), new Positions("a😀b").position(3));
    }
}
