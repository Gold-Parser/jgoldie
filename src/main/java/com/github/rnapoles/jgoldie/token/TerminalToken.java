package com.github.rnapoles.jgoldie.token;

import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.List;
import java.util.Objects;

/** A leaf token: a piece of source text matched by the lexer (including whitespace, comments, EOF, errors). */
public non-sealed class TerminalToken extends Token {
    private final String content;
    private final SourceSpan span;
    private final CommentMode commentMode;

    public TerminalToken(Symbol symbol, String content, SourceSpan span, CommentMode commentMode) {
        super(symbol);
        if (symbol.type() == SymbolType.NON_TERMINAL) {
            throw new IllegalArgumentException("A NonTerminal symbol cannot be used for a terminal token");
        }
        this.content = Objects.requireNonNull(content, "content");
        this.span = Objects.requireNonNull(span, "span");
        this.commentMode = Objects.requireNonNull(commentMode, "commentMode");
    }

    /**
     * A token of a virtual terminal, which the program creates itself (see "Virtual Terminals"): it has no text
     * and sits at {@code at}, a place in the source such as the start of the first token of a line.
     */
    public static TerminalToken virtual(Symbol symbol, SourceSpan at) {
        SourceSpan empty = new SourceSpan(at.file(), at.line(), at.column(), at.startIndex(), at.startIndex(),
                at.line(), at.column());
        return new TerminalToken(symbol, "", empty, CommentMode.NONE);
    }

    /** The exact source text of this token. */
    public final String content() {
        return content;
    }

    @Override public final SourceSpan span() { return span; }
    @Override public final int ruleId() { return -1; }
    @Override public final CommentMode commentMode() { return commentMode; }
    @Override public final List<Token> children() { return List.of(); }
    @Override public final Token firstLeaf() { return this; }
    @Override public final Token lastLeaf() { return this; }

    @Override
    public final <R> R accept(TokenVisitor<R> visitor) {
        return visitor.visitTerminal(this);
    }
}
