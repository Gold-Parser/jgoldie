package com.github.rnapoles.jgoldie.model;

/** Kinds of LALR table actions. Codes match the CGT file format. */
public enum LalrActionType {
    /** target: LALR state index */
    SHIFT(1, "Shift"),
    /** target: rule index */
    REDUCE(2, "Reduce"),
    /** target: LALR state index */
    GOTO(3, "Goto"),
    /** target: unused */
    ACCEPT(4, "Accept");

    private final int code;
    private final String displayName;

    LalrActionType(int code, String displayName) {
        this.code = code;
        this.displayName = displayName;
    }

    public int code() {
        return code;
    }

    public String displayName() {
        return displayName;
    }

    public static LalrActionType fromCode(int code) {
        for (LalrActionType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unexpected LALR action type #" + code);
    }
}
