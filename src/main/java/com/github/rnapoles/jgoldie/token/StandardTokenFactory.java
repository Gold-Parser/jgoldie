package com.github.rnapoles.jgoldie.token;

import com.github.rnapoles.jgoldie.model.Symbol;
import java.util.List;

final class StandardTokenFactory implements TokenFactory {
    static final StandardTokenFactory INSTANCE = new StandardTokenFactory();

    private StandardTokenFactory() {}

    @Override
    public TerminalToken createTerminal(Symbol symbol, String content, SourceSpan span, CommentMode commentMode) {
        return new TerminalToken(symbol, content, span, commentMode);
    }

    @Override
    public NonTerminalToken createNonTerminal(Symbol symbol, List<Token> children, int ruleId) {
        return new NonTerminalToken(symbol, children, ruleId);
    }
}
