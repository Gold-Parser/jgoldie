package com.github.rnapoles.jgoldie.model;

/**
 * The kinds of symbols a GOLD grammar can define.
 * The numeric codes are those used by the CGT file format.
 */
public enum SymbolType {
    NON_TERMINAL(0, "NonTerminal"),
    TERMINAL(1, "Terminal"),
    WHITESPACE(2, "Whitespace"),
    EOF(3, "EOF"),
    COMMENT_START(4, "CommentStart"),
    COMMENT_END(5, "CommentEnd"),
    COMMENT_LINE(6, "CommentLine"),
    ERROR(7, "Error");

    private static final SymbolType[] BY_CODE = new SymbolType[values().length];

    static {
        for (SymbolType type : values()) {
            BY_CODE[type.code] = type;
        }
    }

    private final int code;
    private final String displayName;

    SymbolType(int code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    /** The code stored in CGT files. */
    public int code() {
        return code;
    }

    /** Human-readable name, e.g. {@code "NonTerminal"}. */
    public String displayName() {
        return displayName;
    }

    /** @throws IllegalArgumentException if {@code code} is not a valid symbol type code */
    public static SymbolType fromCode(int code) {
        if (code < 0 || code >= BY_CODE.length) {
            throw new IllegalArgumentException("Unexpected SymbolType #" + code);
        }
        return BY_CODE[code];
    }
}
