package com.github.rnapoles.jgoldie.token;

import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * A node of the token tree (Composite pattern): either a {@link TerminalToken} (a leaf produced by the
 * lexer) or a {@link NonTerminalToken} (an inner node produced by a parser reduction).
 * Iterating a token iterates its direct children.
 */
public abstract sealed class Token implements Iterable<Token> permits TerminalToken, NonTerminalToken {
    private final Symbol symbol;

    Token(Symbol symbol) {
        this.symbol = Objects.requireNonNull(symbol, "symbol");
    }

    public final Symbol symbol() {
        return symbol;
    }

    public final SymbolType type() {
        return symbol.type();
    }

    /** The symbol's name, e.g. {@code "<Add Exp>"} or {@code "Number"}. */
    public final String name() {
        return symbol.name();
    }

    /** The symbol type's display name, e.g. {@code "NonTerminal"}. */
    public final String typeName() {
        return symbol.type().displayName();
    }

    /** Type and name, e.g. {@code "Terminal.Number"}. */
    public final String fullName() {
        return typeName() + "." + name();
    }

    public abstract SourceSpan span();

    public final String file() { return span().file(); }
    /** 1-based line of the token's first character. */
    public final int line() { return span().line(); }
    /** 1-based column of the token's first character. */
    public final int column() { return span().column(); }
    /** 1-based line just after the token's last character. */
    public final int endLine() { return span().endLine(); }
    /** 1-based column just after the token's last character (exclusive). */
    public final int endColumn() { return span().endColumn(); }
    /** 0-based UTF-16 offset of the token's first character in the source. */
    public final int offset() { return span().offset(); }
    /** 0-based UTF-16 offset just after the token's last character. */
    public final int endOffset() { return span().endOffset(); }
    public final int srcIndexStart() { return span().startIndex(); }
    public final int srcIndexEnd() { return span().endIndex(); }
    public final int srcLength() { return span().length(); }

    /** The id of the rule this token was reduced by, or -1 for terminals. */
    public abstract int ruleId();

    public abstract CommentMode commentMode();

    /** Direct children (empty for terminals). */
    public abstract List<Token> children();

    public final int length() {
        return children().size();
    }

    public final Token child(int index) {
        return children().get(index);
    }

    /** The first terminal token in this subtree, or this token if the subtree has none. */
    public abstract Token firstLeaf();

    /** The last terminal token in this subtree, or this token if the subtree has none. */
    public abstract Token lastLeaf();

    public abstract <R> R accept(TokenVisitor<R> visitor);

    @Override
    public final Iterator<Token> iterator() {
        return children().iterator();
    }

    /** Pre-order traversal of all descendants (not including this token). */
    public final TokenTraversal traverse() {
        return new TokenTraversal(this, t -> true);
    }

    /**
     * Pre-order traversal of those descendants that satisfy {@code predicate}. A token that fails the
     * predicate is neither returned nor descended into.
     */
    public final TokenTraversal traverse(Predicate<Token> predicate) {
        return new TokenTraversal(this, predicate);
    }

    public final String toString(TokenToStringMode mode) {
        return mode.render(this);
    }

    /** Renders the token's text using {@link TokenToStringMode#SMART}. */
    @Override
    public final String toString() {
        return toString(TokenToStringMode.SMART);
    }
}
