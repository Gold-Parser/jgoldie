package com.github.rnapoles.jgoldie.exception;

import com.github.rnapoles.jgoldie.lexer.LexResult;

/** The source contained text the language's lexer could not tokenize. */
public class LexException extends ParseException {
    private static final long serialVersionUID = 1L;

    private final transient LexResult lexResult;

    public LexException(LexResult lexResult) {
        super(describe(lexResult));
        this.lexResult = lexResult;
    }

    private static String describe(LexResult result) {
        StringBuilder sb = new StringBuilder();
        result.errors().forEach(e -> sb.append(e).append('\n'));
        return sb.append(result.errors().size()).append(" Error(s)").toString();
    }

    /** All tokens produced, including the error tokens. */
    public LexResult lexResult() {
        return lexResult;
    }
}
