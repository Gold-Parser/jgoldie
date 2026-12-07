package com.github.rnapoles.jgoldie.template.pgt;

import java.util.Optional;

/**
 * The blocks a template can contain. A block starts with {@code ##NAME} and ends with {@code ##END-NAME}.
 * "Loop" blocks repeat their body once per table entry; the others appear once.
 */
public enum BlockType {
    PARAMETERS("PARAMETERS", false),
    SYMBOL_TABLE("SYMBOL-TABLE", false),
    SYMBOLS("SYMBOLS", true),
    RULE_TABLE("RULE-TABLE", false),
    RULES("RULES", true),
    RULE_SYMBOLS("RULE-SYMBOLS", true),
    CHAR_SET_TABLE("CHAR-SET-TABLE", false),
    CHAR_SETS("CHAR-SETS", true),
    CHARS("CHARS", true),
    DFA_TABLE("DFA-TABLE", false),
    DFA_STATES("DFA-STATES", true),
    DFA_EDGES("DFA-EDGES", true),
    LALR_TABLE("LALR-TABLE", false),
    LALR_STATES("LALR-STATES", true),
    LALR_ACTIONS("LALR-ACTIONS", true);

    private final String tagName;
    private final boolean loop;

    BlockType(String tagName, boolean loop) {
        this.tagName = tagName;
        this.loop = loop;
    }

    public String startTag() {
        return "##" + tagName;
    }

    public String endTag() {
        return "##END-" + tagName;
    }

    /** True if the body is repeated for every entry of a table. */
    public boolean isLoop() {
        return loop;
    }

    /**
     * May this block appear directly inside {@code parent} ({@code null} means at the top level of the template)?
     * Row-level blocks may also stand alone at the top level; sub-row blocks need their row block around them.
     */
    public boolean canNestIn(BlockType parent) {
        return switch (this) {
            case PARAMETERS, SYMBOL_TABLE, RULE_TABLE, CHAR_SET_TABLE, DFA_TABLE, LALR_TABLE -> parent == null;
            case SYMBOLS -> parent == null || parent == SYMBOL_TABLE;
            case RULES -> parent == null || parent == RULE_TABLE;
            case CHAR_SETS -> parent == null || parent == CHAR_SET_TABLE;
            case DFA_STATES -> parent == null || parent == DFA_TABLE;
            case LALR_STATES -> parent == null || parent == LALR_TABLE;
            case RULE_SYMBOLS -> parent == RULES;
            case CHARS -> parent == CHAR_SETS;
            case DFA_EDGES -> parent == DFA_STATES;
            case LALR_ACTIONS -> parent == LALR_STATES;
        };
    }

    static Optional<BlockType> forStartTag(String upperCaseName) {
        for (BlockType type : values()) {
            if (type.tagName.equals(upperCaseName)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    static Optional<BlockType> forEndTag(String upperCaseName) {
        return upperCaseName.startsWith("END-") ? forStartTag(upperCaseName.substring(4)) : Optional.empty();
    }
}
