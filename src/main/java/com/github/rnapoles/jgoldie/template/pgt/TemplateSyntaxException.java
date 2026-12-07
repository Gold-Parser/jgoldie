package com.github.rnapoles.jgoldie.template.pgt;

import com.github.rnapoles.jgoldie.exception.GoldieException;

/** A program template (.pgt) is malformed, for example a block that is never closed. */
public class TemplateSyntaxException extends GoldieException {
    private static final long serialVersionUID = 1L;

    private final int line;

    public TemplateSyntaxException(String source, int line, String message) {
        super("%s(%d): %s".formatted(source, line, message));
        this.line = line;
    }

    /** The 1-based line of the template where the problem was found. */
    public int line() {
        return line;
    }
}
