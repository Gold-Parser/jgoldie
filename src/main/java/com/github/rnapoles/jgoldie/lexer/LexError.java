package com.github.rnapoles.jgoldie.lexer;

/** A stretch of source text the lexer could not tokenize. */
public record LexError(String file, int line, int column, String content) {

    /** The offending text with control characters removed and line breaks shown as spaces. */
    public String printableContent() {
        StringBuilder sb = new StringBuilder();
        content.codePoints().forEach(cp -> {
            if (cp == '\r' || cp == '\n') {
                sb.append(' ');
            } else if (!Character.isISOControl(cp)) {
                sb.appendCodePoint(cp);
            }
        });
        return sb.toString();
    }

    @Override
    public String toString() {
        return "%s(%d:%d): Syntax Error: '%s'".formatted(file, line, column, printableContent());
    }
}
