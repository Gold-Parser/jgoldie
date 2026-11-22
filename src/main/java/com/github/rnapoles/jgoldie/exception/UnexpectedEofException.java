package com.github.rnapoles.jgoldie.exception;

import com.github.rnapoles.jgoldie.token.Token;

/** The token stream ended before the parser finished (for example inside an unterminated block comment). */
public class UnexpectedEofException extends ParseException {
    private static final long serialVersionUID = 1L;


    /** @param lastToken the last token examined, or null if there were none */
    public UnexpectedEofException(Token lastToken, String filename) {
        super(lastToken == null
                ? "%s: Unexpected EOF".formatted(filename)
                : "%s(%d:%d): Unexpected EOF".formatted(
                        lastToken.file(), lastToken.line(), lastToken.column()));
    }
}
