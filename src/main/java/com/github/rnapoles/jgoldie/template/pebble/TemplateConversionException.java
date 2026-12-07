package com.github.rnapoles.jgoldie.template.pebble;

import com.github.rnapoles.jgoldie.exception.GoldieException;

/** A {@code .pgt} template contains something that cannot be expressed as a Pebble template. */
public class TemplateConversionException extends GoldieException {
    private static final long serialVersionUID = 1L;

    public TemplateConversionException(String message) {
        super(message);
    }
}
