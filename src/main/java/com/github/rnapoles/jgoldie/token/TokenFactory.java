package com.github.rnapoles.jgoldie.token;

import com.github.rnapoles.jgoldie.model.Symbol;
import java.util.List;

/**
 * Creates tokens for the lexer and parser (Factory Method / Abstract Factory). Supply your own to make
 * the parse tree consist of application-specific subclasses of {@link TerminalToken} / {@link NonTerminalToken}.
 */
public interface TokenFactory {

    TerminalToken createTerminal(Symbol symbol, String content, SourceSpan span, CommentMode commentMode);

    NonTerminalToken createNonTerminal(Symbol symbol, List<Token> children, int ruleId);

    /** The factory that creates plain {@link TerminalToken}s and {@link NonTerminalToken}s. */
    static TokenFactory standard() {
        return StandardTokenFactory.INSTANCE;
    }
}
