package com.github.rnapoles.jgoldie.parser;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.diagnostic.SyntaxDiagnostics;
import com.github.rnapoles.jgoldie.exception.InternalException;
import com.github.rnapoles.jgoldie.exception.UnexpectedEofException;
import com.github.rnapoles.jgoldie.exception.UnexpectedTokenException;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolDescriptions;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.TokenToStringMode;
import com.github.rnapoles.jgoldie.token.CommentMode;
import com.github.rnapoles.jgoldie.token.SourceSpan;
import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.token.TokenFactory;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;import java.util.Map;
import java.util.Objects;

/**
 * The standard GOLD table-driven LALR(1) parser. Each action type is carried out by its own
 * {@link LalrActionHandler}, so the main loop is a plain lookup-and-dispatch.
 */
public final class LalrParser implements Parser {
    /** The default most errors {@link #parseRecovering} collects before it gives up. */
    public static final int DEFAULT_MAX_ERRORS = 100;
    /** After a repair, this many tokens must be consumed before another error is reported (it is likely a knock-on). */
    private static final int QUIET_SHIFTS = 2;

    private final TokenFactory tokenFactory;
    private final Map<LalrActionType, LalrActionHandler> handlers = new EnumMap<>(LalrActionType.class);

    public LalrParser() {
        this(TokenFactory.standard());
    }

    public LalrParser(TokenFactory tokenFactory) {
        this.tokenFactory = Objects.requireNonNull(tokenFactory, "tokenFactory");
        handlers.put(LalrActionType.SHIFT, (s, action, lookahead) -> s.shift(lookahead, action.target()));
        handlers.put(LalrActionType.REDUCE, (s, action, lookahead) -> s.reduce(action.target()));
        handlers.put(LalrActionType.ACCEPT, LalrParser::accept);
        handlers.put(LalrActionType.GOTO, (s, action, lookahead) -> {
            throw new InternalException("Unexpected Goto");
        });
    }

    @Override
    public ParseTree parse(Language language, List<Token> tokens, String filename) {
        var input = new SignificantTokenStream(tokens, filename);
        var session = new ParserSession(language, tokenFactory, input);

        while (!session.isDone()) {
            Token lookahead = input.peek();
            LalrAction action = session.actionFor(lookahead)
                    .orElseThrow(() -> new UnexpectedTokenException(lookahead, session.expectedTerminals()));
            handlers.get(action.type()).handle(session, action, lookahead);
        }
        return session.result();
    }

    @Override
    public ParseOutcome parseRecovering(Language language, List<Token> tokens, String filename) {
        return parseRecovering(language, tokens, filename, DEFAULT_MAX_ERRORS);
    }

    /**
     * Parses and keeps going after a syntax error, so that one run reports several of them.
     *
     * <p>At an error the parser, in this order of preference, (1) deletes the offending token if the one after it
     * fits, (2) assumes the one terminal that would let the offending token fit was missing, or (3) panics:
     * it drops input tokens, and if need be states from its stack, until some token fits again. An error that
     * follows a repair within {@value #QUIET_SHIFTS} tokens is not reported, since it is usually an effect of the
     * repair. When the end of input cannot be made to fit, parsing stops.
     *
     * @param maxErrors stop after this many errors
     */
    public ParseOutcome parseRecovering(Language language, List<Token> tokens, String filename, int maxErrors) {
        var input = new SignificantTokenStream(tokens, filename);
        var session = new ParserSession(language, tokenFactory, input);
        List<Diagnostic> diagnostics = new ArrayList<>();
        boolean repaired = false;
        int quietUntil = 0;

        while (!session.isDone()) {
            Token lookahead;
            try {
                lookahead = input.peek();
            } catch (UnexpectedEofException e) {
                diagnostics.add(SyntaxDiagnostics.unterminatedComment(tokens, filename));
                repaired = true;
                break;
            }
            LalrAction action = session.actionFor(lookahead).orElse(null);
            if (action != null) {
                handlers.get(action.type()).handle(session, action, lookahead);
                continue;
            }

            repaired = true;
            boolean report = session.shiftCount() >= quietUntil;
            Repair repair = new Recovery(language, session, lookahead).repair();
            if (report) {
                diagnostics.add(repair.diagnostic());
            }
            quietUntil = session.shiftCount() + QUIET_SHIFTS;
            if (!repair.canContinue() || diagnostics.size() >= maxErrors) {
                break;
            }
        }
        ParseTree tree = repaired || !diagnostics.isEmpty() ? null : session.result();
        return new ParseOutcome(tree, diagnostics);
    }

    private record Repair(Diagnostic diagnostic, boolean canContinue) {}

    /** Works out and carries out the repair for one error. */
    private final class Recovery {
        private final Language language;
        private final ParserSession session;
        private final Token lookahead;

        Recovery(Language language, ParserSession session, Token lookahead) {
            this.language = language;
            this.session = session;
            this.lookahead = lookahead;
        }

        Repair repair() {
            List<String> expected = session.expectedTerminals();
            boolean atEnd = lookahead.type() == SymbolType.EOF;
            Token previous = session.lastShifted();
            int lookaheadId = lookahead.symbol().id();

            List<Symbol> insertable = new ArrayList<>();
            for (Symbol symbol : session.expectedTerminalSymbols()) {
                if (session.wouldAccept(0, symbol.id(), lookaheadId)) {
                    insertable.add(symbol);
                }
            }
            Token next = atEnd ? null : tokenAfterLookahead();
            boolean deletionWorks = next != null && session.wouldAccept(0, next.symbol().id());
            boolean newLine = previous != null && lookahead.line() > previous.endLine();

            if (insertable.size() == 1 && (atEnd || !deletionWorks || newLine)) {
                Symbol missing = insertable.get(0);
                SourceSpan at = previous != null ? previous.span().endPoint() : lookahead.span().startPoint();
                String text = literalText(missing);
                Diagnostic.Suggestion suggestion = text == null ? null
                        : new Diagnostic.Suggestion(Diagnostic.Suggestion.Action.INSERT, text, at);
                Diagnostic diagnostic = SyntaxDiagnostics.unexpectedToken(lookahead, expected, suggestion);
                insert(missing, text == null ? "" : text, at);
                return new Repair(diagnostic, true);
            }
            if (deletionWorks) {
                String text = lookahead.toString(TokenToStringMode.FULL);
                Diagnostic.Suggestion suggestion = new Diagnostic.Suggestion(
                        Diagnostic.Suggestion.Action.DELETE, text, lookahead.span());
                Diagnostic diagnostic = SyntaxDiagnostics.unexpectedToken(lookahead, expected, suggestion);
                session.input().consume();
                return new Repair(diagnostic, true);
            }
            Diagnostic diagnostic = SyntaxDiagnostics.unexpectedToken(lookahead, expected, null);
            return new Repair(diagnostic, panic());
        }

        private Token tokenAfterLookahead() {
            SignificantTokenStream fork = session.input().fork();
            fork.consume();
            try {
                return fork.peek();
            } catch (UnexpectedEofException e) {
                return null;
            }
        }

        /** Drops tokens, and stack states if needed, until the parser can take a token again. */
        private boolean panic() {
            SignificantTokenStream scan = session.input().fork();
            int discarded = 0;
            while (true) {
                Token token;
                try {
                    token = scan.peek();
                } catch (UnexpectedEofException e) {
                    return false;
                }
                for (int popped = 0; popped <= session.stackSize(); popped++) {
                    if ((discarded > 0 || popped > 0) && session.wouldAccept(popped, token.symbol().id())) {
                        for (int i = 0; i < discarded; i++) {
                            session.input().consume();
                        }
                        session.popTo(popped);
                        return true;
                    }
                }
                if (token.type() == SymbolType.EOF) {
                    return false;
                }
                scan.consume();
                discarded++;
            }
        }

        private void insert(Symbol symbol, String text, SourceSpan at) {
            Token missing = tokenFactory.createTerminal(symbol, text, at, CommentMode.NONE);
            while (true) {
                LalrAction action = session.actionFor(missing)
                        .orElseThrow(() -> new InternalException("Cannot insert " + symbol.name()));
                if (action.type() == LalrActionType.REDUCE) {
                    session.reduce(action.target());
                } else if (action.type() == LalrActionType.SHIFT) {
                    session.shiftSynthetic(missing, action.target());
                    return;
                } else {
                    throw new InternalException("Cannot insert " + symbol.name());
                }
            }
        }

        /**
         * The text of a terminal that is always written the same way, or null if it stands for many texts (such as
         * {@code Number}). Punctuation and all-lower-case words count as fixed; this is a convention, since a
         * compiled grammar does not record which terminals were written as literals.
         */
        private String literalText(Symbol symbol) {
            String name = symbol.name();
            if (name.isEmpty()) {
                return null;
            }
            boolean word = name.chars().allMatch(c -> Character.isLetterOrDigit(c) || c == '_');
            if (!word) {
                return name;
            }
            return name.chars().noneMatch(Character::isUpperCase) && !SymbolDescriptions.of(symbol).isEmpty() ? name : null;
        }
    }

    private static void accept(ParserSession session, LalrAction action, Token lookahead) {
        if (!session.input().atLastToken()) {
            throw new InternalException("Extra tokens exist beyond end of parsing. Current token: #%d of %d"
                    .formatted(session.input().index(), session.input().size()));
        }
        session.finish();
    }
}
