package com.semitwist.goldie.pebble;

import com.semitwist.goldie.exception.GoldieException;

/** A Pebble template could not be compiled or rendered. */
public class PebbleGenerationException extends GoldieException {
    private static final long serialVersionUID = 1L;

    public PebbleGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
