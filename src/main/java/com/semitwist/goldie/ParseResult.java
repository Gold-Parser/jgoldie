package com.semitwist.goldie;

import com.semitwist.goldie.lexer.LexResult;
import com.semitwist.goldie.parser.ParseTree;
import com.semitwist.goldie.token.Token;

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
