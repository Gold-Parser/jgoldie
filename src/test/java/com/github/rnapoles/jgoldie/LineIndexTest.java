package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.lexer.LineIndex;
import org.junit.jupiter.api.Test;

class LineIndexTest {

    @Test
    void handlesUnixWindowsAndOldMacLineEndings() {
        //                     0123 4 5678 9
        LineIndex lines = new LineIndex("a\nb\r\nc\rd");
        assertEquals(4, lines.lineCount());
        assertEquals(1, lines.lineOf(0));
        assertEquals(1, lines.lineOf(1));   // the '\n' belongs to the line it terminates
        assertEquals(2, lines.lineOf(2));
        assertEquals(2, lines.lineOf(4));   // the '\n' of "\r\n"
        assertEquals(3, lines.lineOf(5));
        assertEquals(4, lines.lineOf(7));
        assertEquals(1, lines.columnOf(7));
    }

    @Test
    void columnsAreOneBased() {
        LineIndex lines = new LineIndex("abc\ndef");
        assertEquals(1, lines.columnOf(0));
        assertEquals(3, lines.columnOf(2));
        assertEquals(1, lines.columnOf(4));
        assertEquals(3, lines.columnOf(6));
    }

    @Test
    void emptySourceHasOneLine() {
        LineIndex lines = new LineIndex("");
        assertEquals(1, lines.lineCount());
        assertEquals(1, lines.lineOf(0));
        assertEquals(1, lines.columnOf(0));
    }

    @Test
    void endOfSourceAfterTrailingNewlineIsOnNextLine() {
        LineIndex lines = new LineIndex("a\n");
        assertEquals(2, lines.lineOf(2));
        assertEquals(1, lines.columnOf(2));
    }

    @Test
    void detectsLineTerminators() {
        assertTrue(LineIndex.containsLineTerminator("a\nb"));
        assertTrue(LineIndex.containsLineTerminator("\r"));
        assertFalse(LineIndex.containsLineTerminator("abc"));
    }
}
