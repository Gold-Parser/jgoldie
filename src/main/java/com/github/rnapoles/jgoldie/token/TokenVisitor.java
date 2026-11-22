package com.github.rnapoles.jgoldie.token;

/** Visitor over the two kinds of tokens (Composite pattern). */
public interface TokenVisitor<R> {
    R visitTerminal(TerminalToken token);

    R visitNonTerminal(NonTerminalToken token);
}
