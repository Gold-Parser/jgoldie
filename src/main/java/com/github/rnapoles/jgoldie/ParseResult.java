package com.github.rnapoles.jgoldie;

import com.github.rnapoles.jgoldie.lexer.LexResult;
import com.github.rnapoles.jgoldie.parser.ParseTree;
import com.github.rnapoles.jgoldie.token.Token;

/** A successfully lexed and parsed source: the tokens plus the parse tree. */
public record ParseResult(LexResult lexResult, ParseTree tree) {

    /** The root of the parse tree. */
    public Token root() {
        return tree.root();
    }

    /** The original source text; token indices refer to it. */
    public String source() {
        return lexResult.source();
    }
}
