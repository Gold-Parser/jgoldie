package com.github.rnapoles.jgoldie.lsp;

import java.util.Arrays;
import java.util.Map;

/**
 * Converts between text offsets and LSP positions (0-based line, 0-based UTF-16 character). Goldie's own offsets are
 * UTF-16 indices too, so no re-encoding is needed. Line breaks are {@code \n}, {@code \r\n} and a lone {@code \r}.
 */
public final class Positions {
    private final int length;
    private final int[] lineStarts;

    public Positions(String text) {
        this.length = text.length();
        int[] starts = new int[16];
        int count = 0;
        starts[count++] = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                i++;
            } else if (c != '\n' && c != '\r') {
                continue;
            }
            if (count == starts.length) {
                starts = Arrays.copyOf(starts, count * 2);
            }
            starts[count++] = i + 1;
        }
        this.lineStarts = Arrays.copyOf(starts, count);
    }

    public int lineCount() {
        return lineStarts.length;
    }

    public int lineStart(int line) {
        return lineStarts[Math.max(0, Math.min(line, lineStarts.length - 1))];
    }

    public int lineOf(int offset) {
        int pos = Arrays.binarySearch(lineStarts, Math.max(0, Math.min(offset, length)));
        return pos >= 0 ? pos : -pos - 2;
    }

    /** The offset of a position; a position past the end of its line or of the text is clamped. */
    public int offset(int line, int character) {
        if (line >= lineStarts.length) {
            return length;
        }
        int start = lineStarts[Math.max(line, 0)];
        int next = line + 1 < lineStarts.length ? lineStarts[line + 1] : length;
        return Math.min(start + Math.max(character, 0), next);
    }

    public Map<String, Object> position(int offset) {
        int clamped = Math.max(0, Math.min(offset, length));
        int line = lineOf(clamped);
        return Json.obj("line", line, "character", clamped - lineStarts[line]);
    }

    public Map<String, Object> range(int start, int end) {
        return Json.obj("start", position(start), "end", position(end));
    }
}
