package com.semitwist.goldie.exception;

/** An invariant inside Goldie (or the language tables) was violated. */
public class InternalException extends ParseException {
    private static final long serialVersionUID = 1L;

    public InternalException(String message) {
        super("Internal Goldie Error: " + message);
    }
}
