package com.github.rnapoles.jgoldie.exception;

/** Root of all exceptions thrown by Goldie. */
public class GoldieException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public GoldieException(String message) {
        super(message);
    }

    public GoldieException(String message, Throwable cause) {
        super(message, cause);
    }
}
