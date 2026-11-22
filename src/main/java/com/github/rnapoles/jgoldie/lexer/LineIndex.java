package com.github.rnapoles.jgoldie.lexer;

import java.util.Arrays;

/**
 * Maps character offsets to 1-based line and column numbers.
 * Line terminators are {@code "\n"}, {@code "\r\n"} and a lone {@code "\r"}.
 */
public final class LineIndex {
    private final int[] lineStarts;

    public LineIndex(CharSequence source) {
        int[] starts = new int[16];
        int count = 0;
        starts[count++] = 0;
        int length = source.length();
        for (int i = 0; i < length; i++) {
            char c = source.charAt(i);
            if (c == '\r' && i + 1 < length && source.charAt(i + 1) == '\n') {
                i++;
                c = '\n';
            }
            if (c == '\n' || c == '\r') {
                if (count == starts.length) {
                    starts = Arrays.copyOf(starts, count * 2);
                }
                starts[count++] = i + 1;
            }
        }
        this.lineStarts = Arrays.copyOf(starts, count);
    }

    public int lineCount() {
        return lineStarts.length;
    }

    /** 1-based line containing {@code index}. */
    public int lineOf(int index) {
        int pos = Arrays.binarySearch(lineStarts, index);
        int zeroBased = pos >= 0 ? pos : -pos - 2;
        return Math.max(zeroBased, 0) + 1;
    }

    /** 1-based column of {@code index} within its line. */
    public int columnOf(int index) {
        return index - lineStarts[lineOf(index) - 1] + 1;
    }

    /** True if {@code text} contains any line terminator character. */
    public static boolean containsLineTerminator(CharSequence text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\r') {
                return true;
            }
        }
        return false;
    }
}
