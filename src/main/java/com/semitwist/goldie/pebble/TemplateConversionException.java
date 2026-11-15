package com.semitwist.goldie.pebble;

import com.semitwist.goldie.exception.GoldieException;

/** A {@code .pgt} template contains something that cannot be expressed as a Pebble template. */
public class TemplateConversionException extends GoldieException {
    private static final long serialVersionUID = 1L;

    public TemplateConversionException(String message) {
        super(message);
    }
}
