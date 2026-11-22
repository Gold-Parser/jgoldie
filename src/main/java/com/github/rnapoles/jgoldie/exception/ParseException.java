package com.github.rnapoles.jgoldie.exception;

/** The source text could not be lexed or parsed. */
public class ParseException extends GoldieException {
    private static final long serialVersionUID = 1L;

    public ParseException(String message) {
        super(message);
    }
}
