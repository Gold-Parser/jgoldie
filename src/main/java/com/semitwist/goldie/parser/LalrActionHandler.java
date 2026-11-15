package com.semitwist.goldie.parser;

import com.semitwist.goldie.model.LalrAction;
import com.semitwist.goldie.token.Token;

/** Carries out one kind of LALR action (Strategy). */
@FunctionalInterface
interface LalrActionHandler {
    void handle(ParserSession session, LalrAction action, Token lookahead);
}
