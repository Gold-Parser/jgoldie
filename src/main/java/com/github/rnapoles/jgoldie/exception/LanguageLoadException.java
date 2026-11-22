package com.github.rnapoles.jgoldie.exception;

/** A language (CGT file or grammar) could not be loaded or saved. */
public class LanguageLoadException extends GoldieException {
    private static final long serialVersionUID = 1L;

    public LanguageLoadException(String message) {
        super(message);
    }

    public LanguageLoadException(String message, String language, Throwable cause) {
        super(describe(message, language), cause);
    }

    private static String describe(String message, String language) {
        String full = "Language '%s'".formatted(language);
        return message.isEmpty() ? full : full + ": " + message;
    }
}
