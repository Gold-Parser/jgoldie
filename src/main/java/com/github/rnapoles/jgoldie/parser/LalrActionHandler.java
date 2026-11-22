package com.github.rnapoles.jgoldie.parser;

import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.token.Token;

/** Carries out one kind of LALR action (Strategy). */
@FunctionalInterface
interface LalrActionHandler {
    void handle(ParserSession session, LalrAction action, Token lookahead);
}
