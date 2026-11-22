package com.github.rnapoles.jgoldie.cgt;

import com.github.rnapoles.jgoldie.exception.LanguageLoadException;

/** The five value types of the CGT format, identified by a one-character code. */
enum CgtDataType {
    EMPTY('E'), BYTE('b'), BOOLEAN('B'), INTEGER('I'), STRING('S');

    private final char code;

    CgtDataType(char code) {
        this.code = code;
    }

    char code() {
        return code;
    }

    static CgtDataType fromCode(int code) {
        for (CgtDataType type : values()) {
            if (type.code == code) {
                return type;
            }
        }
        throw new LanguageLoadException("Unknown DataType #%d '%c'".formatted(code, (char) code));
    }
}
