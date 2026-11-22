package com.github.rnapoles.jgoldie.parser;

import com.github.rnapoles.jgoldie.exception.UnexpectedEofException;
import com.github.rnapoles.jgoldie.lexer.LineIndex;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.TerminalToken;
import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.token.TokenToStringMode;
import java.util.List;

/**
 * A cursor over a token list that silently skips whitespace, error tokens and comments, so the parser only
 * ever sees real terminals and the EOF token.
 */
final class SignificantTokenStream {
    private final List<Token> tokens;
    private final String filename;
    private int index;
    private Token lastExamined;
    private Token pending;

    SignificantTokenStream(List<Token> tokens, String filename) {
        this.tokens = tokens;
        this.filename = filename;
    }

    /**
     * An independent cursor at the same place, for looking ahead without moving this one. The current token
     * is the first one it returns.
     */
    SignificantTokenStream fork() {
        peek();
        SignificantTokenStream copy = new SignificantTokenStream(tokens, filename);
        copy.index = index;
        return copy;
    }

    /** The next significant token, without consuming it. */
    Token peek() {
        if (pending == null) {
            pending = advanceToSignificant();
        }
        return pending;
    }

    /** Consumes the token last returned by {@link #peek()}. */
    void consume() {
        peek();
        pending = null;
        index++;
    }

    /** True if the current significant token is the last element of the list. */
    boolean atLastToken() {
        peek();
        return index >= tokens.size() - 1;
    }

    int index() {
        return index;
    }

    int size() {
        return tokens.size();
    }

    private Token advanceToSignificant() {
        boolean inComment = false;
        boolean lineComment = false;
        while (true) {
            if (index >= tokens.size()) {
                throw new UnexpectedEofException(lastExamined, filename);
            }
            Token token = tokens.get(index);
            lastExamined = token;

            if (!inComment) {
                if (token.type() == SymbolType.COMMENT_LINE) {
                    inComment = true;
                    lineComment = true;
                } else if (token.type() == SymbolType.COMMENT_START) {
                    inComment = true;
                    lineComment = false;
                }
            } else if (lineComment) {
                if (LineIndex.containsLineTerminator(textOf(token))) {
                    inComment = false;
                }
            } else if (token.type() == SymbolType.COMMENT_END) {
                inComment = false;
            }

            boolean significant = token.type() == SymbolType.TERMINAL || token.type() == SymbolType.EOF;
            if (!inComment && significant) {
                return token;
            }
            index++;
        }
    }

    private static String textOf(Token token) {
        return token instanceof TerminalToken t ? t.content() : token.toString(TokenToStringMode.FULL);
    }
}
