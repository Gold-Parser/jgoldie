package com.github.rnapoles.jgoldie.diagnostic;

/**
 * One line per diagnostic: {@code file(line:column): message}, the same shape as the messages of the parser's
 * exceptions. Long lists of expected tokens are shortened unless the limit is 0.
 */
public final class TextDiagnosticRenderer implements DiagnosticRenderer {
    /** The default number of expected tokens named in a message. */
    public static final int DEFAULT_EXPECTED_LIMIT = 10;

    private final int expectedLimit;

    public TextDiagnosticRenderer() {
        this(DEFAULT_EXPECTED_LIMIT);
    }

    /** @param expectedLimit the most expected tokens to name; 0 or less names all of them */
    public TextDiagnosticRenderer(int expectedLimit) {
        this.expectedLimit = expectedLimit;
    }

    @Override
    public String render(Diagnostic d) {
        return "%s(%d:%d): %s".formatted(d.file(), d.span().line(), d.span().column(), Messages.of(d, expectedLimit));
    }
}
