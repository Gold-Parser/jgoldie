package com.semitwist.goldie.lexer;

import com.semitwist.goldie.token.Token;
import java.util.List;

/**
 * The outcome of lexing: every token (including whitespace, comments, error tokens and the final EOF),
 * plus the errors found. Lexing never fails on a syntax error; check {@link #hasErrors()}.
 */
public record LexResult(String source, String filename, List<Token> tokens, List<LexError> errors) {
    public LexResult {
        tokens = List.copyOf(tokens);
        errors = List.copyOf(errors);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }
}
