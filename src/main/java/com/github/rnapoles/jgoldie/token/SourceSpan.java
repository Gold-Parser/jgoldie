package com.github.rnapoles.jgoldie.token;

/**
 * Where a token lives in its source. Lines and columns are 1-based; indices are 0-based
 * UTF-16 offsets into the source string, with {@code endIndex} exclusive.
 *
 * <p>{@code endLine} and {@code endColumn} are the position just after the token's last character (so they are
 * exclusive too: a token {@code abc} at 1:5 ends at 1:8, and a token that ends with a line break ends at
 * column 1 of the next line). An empty span has the same start and end.
 */
public record SourceSpan(String file, int line, int column, int startIndex, int endIndex, int endLine, int endColumn) {

    private static final SourceSpan UNKNOWN = new SourceSpan("", 0, 0, 0, 0, 0, 0);

    /**
     * A span that stays on one line (its end is worked out as {@code column + length}). Use the full constructor
     * for text that may contain line breaks.
     */
    public SourceSpan(String file, int line, int column, int startIndex, int endIndex) {
        this(file, line, column, startIndex, endIndex, line, column + (endIndex - startIndex));
    }

    /** Used for tokens that have no position, such as an empty non-terminal. */
    public static SourceSpan unknown() {
        return UNKNOWN;
    }

    public int length() {
        return endIndex - startIndex;
    }

    /** The absolute (0-based, UTF-16) offset of the first character; same as {@link #startIndex()}. */
    public int offset() {
        return startIndex;
    }

    /** The absolute offset just after the last character; same as {@link #endIndex()}. */
    public int endOffset() {
        return endIndex;
    }

    /** An empty span at this span's end. */
    public SourceSpan endPoint() {
        return new SourceSpan(file, endLine, endColumn, endIndex, endIndex, endLine, endColumn);
    }

    /** An empty span at this span's start. */
    public SourceSpan startPoint() {
        return new SourceSpan(file, line, column, startIndex, startIndex, line, column);
    }

    /** The span from this span's start to {@code last}'s end. */
    public SourceSpan through(SourceSpan last) {
        return new SourceSpan(file, line, column, startIndex, last.endIndex, last.endLine, last.endColumn);
    }
}
