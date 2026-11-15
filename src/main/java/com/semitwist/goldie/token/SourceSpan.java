package com.semitwist.goldie.token;

/**
 * Where a token lives in its source. Lines and columns are 1-based; indices are 0-based
 * UTF-16 offsets into the source string, with {@code endIndex} exclusive.
 */
public record SourceSpan(String file, int line, int column, int startIndex, int endIndex) {

    private static final SourceSpan UNKNOWN = new SourceSpan("", 0, 0, 0, 0);

    /** Used for tokens that have no position, such as an empty non-terminal. */
    public static SourceSpan unknown() {
        return UNKNOWN;
    }

    public int length() {
        return endIndex - startIndex;
    }
}
