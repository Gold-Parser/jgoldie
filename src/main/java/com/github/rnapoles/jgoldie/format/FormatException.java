package com.github.rnapoles.jgoldie.format;

/** The formatter's own safety check failed: formatting would have changed more than white space. */
public final class FormatException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    FormatException(String message) {
        super(message);
    }
}
