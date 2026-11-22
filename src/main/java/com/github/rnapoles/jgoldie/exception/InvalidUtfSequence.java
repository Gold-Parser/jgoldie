package com.github.rnapoles.jgoldie.exception;

/** The source text is not valid Unicode. */
public class InvalidUtfSequence extends ParseException {
    private static final long serialVersionUID = 1L;

    public InvalidUtfSequence(String file, int line, int column) {
        super("%s(%d:%d): Invalid UTF Sequence".formatted(file, line, column));
    }
}
