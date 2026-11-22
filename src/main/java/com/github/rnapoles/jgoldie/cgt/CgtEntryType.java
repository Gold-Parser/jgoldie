package com.github.rnapoles.jgoldie.cgt;

import static com.github.rnapoles.jgoldie.cgt.CgtDataType.BOOLEAN;
import static com.github.rnapoles.jgoldie.cgt.CgtDataType.EMPTY;
import static com.github.rnapoles.jgoldie.cgt.CgtDataType.INTEGER;
import static com.github.rnapoles.jgoldie.cgt.CgtDataType.STRING;

import com.github.rnapoles.jgoldie.exception.LanguageLoadException;
import java.util.List;

/**
 * The kinds of record in a CGT file. Each has a one-character code and a fixed leading field layout;
 * any further values (rule sub-symbols, DFA edges, LALR actions...) are variable-length and untyped.
 */
enum CgtEntryType {
    PARAMETERS('P', "Parameters", STRING, STRING, STRING, STRING, BOOLEAN, INTEGER),
    TABLE_COUNTS('T', "TableCounts", INTEGER, INTEGER, INTEGER, INTEGER, INTEGER),
    CHARACTER_SET('C', "CharacterSetTable", INTEGER, STRING),
    SYMBOLS('S', "Symbols", INTEGER, STRING, INTEGER),
    RULES('R', "Rules", INTEGER, INTEGER, EMPTY),
    INITIAL_STATES('I', "InitialStates", INTEGER, INTEGER),
    DFA_STATES('D', "DFAStates", INTEGER, BOOLEAN, INTEGER, EMPTY),
    LALR_STATES('L', "LALRStates", INTEGER, EMPTY);

    private final char code;
    private final String displayName;
    private final List<CgtDataType> fixedFormat;

    CgtEntryType(char code, String displayName, CgtDataType... fixedFormat) {
        this.code = code;
        this.displayName = displayName;
        this.fixedFormat = List.of(fixedFormat);
    }

    char code() {
        return code;
    }

    String displayName() {
        return displayName;
    }

    List<CgtDataType> fixedFormat() {
        return fixedFormat;
    }

    static CgtEntryType fromCode(int code) {
        for (CgtEntryType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new LanguageLoadException("Unknown entry type #%d (%c)".formatted(code, (char) code));
    }
}
