package com.github.rnapoles.jgoldie.cgt;

import com.github.rnapoles.jgoldie.exception.LanguageLoadException;

/** One typed value inside a CGT record. */
sealed interface CgtValue {

    CgtDataType type();

    default int asInt() {
        throw mismatch(CgtDataType.INTEGER);
    }

    default boolean asBoolean() {
        throw mismatch(CgtDataType.BOOLEAN);
    }

    default int asByte() {
        throw mismatch(CgtDataType.BYTE);
    }

    default String asString() {
        throw mismatch(CgtDataType.STRING);
    }

    private LanguageLoadException mismatch(CgtDataType wanted) {
        return new LanguageLoadException("Type is %s, not %s".formatted(type(), wanted));
    }

    record Empty() implements CgtValue {
        @Override public CgtDataType type() { return CgtDataType.EMPTY; }
    }

    record Byte(int value) implements CgtValue {
        @Override public CgtDataType type() { return CgtDataType.BYTE; }
        @Override public int asByte() { return value; }
    }

    record Bool(boolean value) implements CgtValue {
        @Override public CgtDataType type() { return CgtDataType.BOOLEAN; }
        @Override public boolean asBoolean() { return value; }
    }

    /** A signed 16-bit integer. */
    record Int(int value) implements CgtValue {
        @Override public CgtDataType type() { return CgtDataType.INTEGER; }
        @Override public int asInt() { return value; }
    }

    record Str(String value) implements CgtValue {
        @Override public CgtDataType type() { return CgtDataType.STRING; }
        @Override public String asString() { return value; }
    }
}
