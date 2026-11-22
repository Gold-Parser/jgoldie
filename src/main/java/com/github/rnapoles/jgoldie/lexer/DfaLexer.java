package com.github.rnapoles.jgoldie.lexer;

import com.github.rnapoles.jgoldie.exception.InvalidUtfSequence;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.TokenToStringMode;
import com.github.rnapoles.jgoldie.token.CommentMode;
import com.github.rnapoles.jgoldie.token.SourceSpan;
import com.github.rnapoles.jgoldie.token.TerminalToken;
import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.token.TokenFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The standard GOLD lexer: a longest-match (maximal munch) walk over the language's DFA, backtracking to
 * the last accepting state when it gets stuck. Unrecognised characters become error tokens, adjacent
 * error tokens are merged, and the lexer tracks line/block comment mode.
 */
public final class DfaLexer implements Lexer {
    private final TokenFactory tokenFactory;

    public DfaLexer() {
        this(TokenFactory.standard());
    }

    public DfaLexer(TokenFactory tokenFactory) {
        this.tokenFactory = Objects.requireNonNull(tokenFactory, "tokenFactory");
    }

    @Override
    public LexResult lex(Language language, String source, String filename) {
        return new Run(language, source, filename).execute();
    }

    /** What a single scan found: text {@code [start, end)} and the symbol it is. */
    private record Scan(int end, Symbol symbol) {}

    /** All mutable state of one lexing run, so the lexer itself stays reusable and thread-safe. */
    private final class Run {
        private final Language lang;
        private final String source;
        private final String filename;
        private final LineIndex lines;
        private final List<Token> tokens = new ArrayList<>();
        private CommentMode commentMode = CommentMode.NONE;

        Run(Language lang, String source, String filename) {
            this.lang = lang;
            this.source = source;
            this.filename = filename;
            this.lines = new LineIndex(source);
        }

        LexResult execute() {
            int pos = 0;
            while (pos < source.length()) {
                Scan scan = scanFrom(pos);
                emit(scan.symbol(), pos, scan.end());
                pos = scan.end();
            }
            emit(lang.eofSymbol(), pos, pos);
            return new LexResult(source, filename, tokens, collectErrors());
        }

        /** Walks the DFA from {@code start}; always makes progress. */
        private Scan scanFrom(int start) {
            int state = lang.initialDfaState();
            int pos = start;
            int acceptEnd = -1;
            int acceptState = -1;

            while (pos < source.length()) {
                int codePoint = codePointAt(pos);
                int next = nextState(state, codePoint);
                if (next < 0) {
                    if (acceptEnd >= 0) {
                        return accepted(acceptState, acceptEnd);
                    }
                    // Nothing valid so far: the consumed prefix plus the offending character is an error.
                    return new Scan(pos + Character.charCount(codePoint), lang.errorSymbol());
                }
                state = next;
                pos += Character.charCount(codePoint);
                if (lang.dfaState(state).accept()) {
                    acceptEnd = pos;
                    acceptState = state;
                }
            }
            return acceptEnd >= 0 ? accepted(acceptState, acceptEnd) : new Scan(pos, lang.errorSymbol());
        }

        private Scan accepted(int state, int end) {
            return new Scan(end, lang.symbol(lang.dfaState(state).acceptSymbolIndex()));
        }

        private int nextState(int state, int codePoint) {
            DfaState dfaState = lang.dfaState(state);
            for (DfaEdge edge : dfaState.edges()) {
                if (lang.charSet(edge.charSetIndex()).matches(codePoint)) {
                    return edge.targetStateIndex();
                }
            }
            return -1;
        }

        private int codePointAt(int index) {
            char c = source.charAt(index);
            if (Character.isHighSurrogate(c)) {
                if (index + 1 >= source.length() || !Character.isLowSurrogate(source.charAt(index + 1))) {
                    throw invalidUtf(index);
                }
                return source.codePointAt(index);
            }
            if (Character.isLowSurrogate(c)) {
                throw invalidUtf(index);
            }
            return c;
        }

        private InvalidUtfSequence invalidUtf(int index) {
            return new InvalidUtfSequence(filename, lines.lineOf(index), lines.columnOf(index));
        }

        private void emit(Symbol symbol, int start, int end) {
            String text = source.substring(start, end);
            CommentMode modeAtStart = commentMode;
            SourceSpan span = new SourceSpan(filename, lines.lineOf(start), lines.columnOf(start), start, end,
                    lines.lineOf(end), lines.columnOf(end));

            TerminalToken token = tokenFactory.createTerminal(symbol, text, span, modeAtStart);
            if (symbol.type() == SymbolType.ERROR && !tokens.isEmpty()
                    && tokens.get(tokens.size() - 1).type() == SymbolType.ERROR) {
                token = mergeErrors((TerminalToken) tokens.remove(tokens.size() - 1), token);
            }
            tokens.add(token);

            updateCommentMode(symbol.type(), text);
        }

        private TerminalToken mergeErrors(TerminalToken first, TerminalToken second) {
            SourceSpan a = first.span();
            SourceSpan merged = a.through(second.span());
            return tokenFactory.createTerminal(
                    first.symbol(), first.content() + second.content(), merged, first.commentMode());
        }

        private void updateCommentMode(SymbolType type, String text) {
            CommentMode modeAtStart = commentMode;
            if (modeAtStart == CommentMode.NONE && type == SymbolType.COMMENT_START) {
                commentMode = CommentMode.BLOCK;
            } else if (modeAtStart == CommentMode.NONE && type == SymbolType.COMMENT_LINE) {
                commentMode = CommentMode.LINE;
            } else if (modeAtStart == CommentMode.BLOCK && type == SymbolType.COMMENT_END) {
                commentMode = CommentMode.NONE;
            } else if (modeAtStart == CommentMode.LINE && LineIndex.containsLineTerminator(text)) {
                commentMode = CommentMode.NONE;
            }
        }

        private List<LexError> collectErrors() {
            List<LexError> errors = new ArrayList<>();
            for (Token token : tokens) {
                if (token.type() == SymbolType.ERROR && token.commentMode() == CommentMode.NONE) {
                    errors.add(new LexError(token.file(), token.line(), token.column(),
                            token.toString(TokenToStringMode.FULL)));
                }
            }
            return errors;
        }
    }
}
