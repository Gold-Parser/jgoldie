package com.semitwist.goldie.token;

import com.semitwist.goldie.model.Symbol;
import com.semitwist.goldie.model.SymbolType;
import java.util.List;

/** An inner token: the result of reducing a grammar rule. */
public non-sealed class NonTerminalToken extends Token {
    private final List<Token> children;
    private final int ruleId;
    private final Token firstLeaf;
    private final Token lastLeaf;
    private final SourceSpan span;

    public NonTerminalToken(Symbol symbol, List<Token> children, int ruleId) {
        super(symbol);
        if (symbol.type() != SymbolType.NON_TERMINAL) {
            throw new IllegalArgumentException("Only a NonTerminal symbol can be used for a non-terminal token");
        }
        this.children = List.copyOf(children);
        this.ruleId = ruleId;
        this.firstLeaf = findFirstLeaf();
        this.lastLeaf = findLastLeaf();
        this.span = computeSpan();
    }

    private Token findFirstLeaf() {
        for (Token child : children) {
            Token leaf = child.firstLeaf();
            if (leaf.type() != SymbolType.NON_TERMINAL) {
                return leaf;
            }
        }
        return this;
    }

    private Token findLastLeaf() {
        for (int i = children.size() - 1; i >= 0; i--) {
            Token leaf = children.get(i).lastLeaf();
            if (leaf.type() != SymbolType.NON_TERMINAL) {
                return leaf;
            }
        }
        return this;
    }

    private SourceSpan computeSpan() {
        if (firstLeaf == this) {
            return SourceSpan.unknown();
        }
        SourceSpan first = firstLeaf.span();
        return new SourceSpan(first.file(), first.line(), first.column(), first.startIndex(), lastLeaf.span().endIndex());
    }

    @Override public final SourceSpan span() { return span; }
    @Override public final int ruleId() { return ruleId; }
    @Override public final CommentMode commentMode() { return CommentMode.NONE; }
    @Override public final List<Token> children() { return children; }
    @Override public final Token firstLeaf() { return firstLeaf; }
    @Override public final Token lastLeaf() { return lastLeaf; }

    @Override
    public final <R> R accept(TokenVisitor<R> visitor) {
        return visitor.visitNonTerminal(this);
    }
}
