package com.github.rnapoles.jgoldie.exception;

public class LanguageNotFoundException extends LanguageLoadException {
    private static final long serialVersionUID = 1L;

    public LanguageNotFoundException(String language, Throwable cause) {
        super("Not found", language, cause);
    }
}
