package com.semitwist.goldie.exception;

import com.semitwist.goldie.token.Token;
import com.semitwist.goldie.token.TokenToStringMode;

/** The parser met a token its LALR table has no action for. */
public class UnexpectedTokenException extends ParseException {
    private static final long serialVersionUID = 1L;

    private final transient Token token;

    public UnexpectedTokenException(Token token) {
        super("%s(%d:%d): Unexpected %s: '%s'".formatted(
                token.file(), token.line(), token.column(), token.name(), token.toString(TokenToStringMode.FULL)));
        this.token = token;
    }

    public Token token() {
        return token;
    }
}
