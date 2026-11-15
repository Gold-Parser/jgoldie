package com.semitwist.goldie.parser;

import com.semitwist.goldie.exception.InternalException;
import com.semitwist.goldie.exception.UnexpectedTokenException;
import com.semitwist.goldie.model.LalrAction;
import com.semitwist.goldie.model.LalrActionType;
import com.semitwist.goldie.model.Language;
import com.semitwist.goldie.token.Token;
import com.semitwist.goldie.token.TokenFactory;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The standard GOLD table-driven LALR(1) parser. Each action type is carried out by its own
 * {@link LalrActionHandler}, so the main loop is a plain lookup-and-dispatch.
 */
public final class LalrParser implements Parser {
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

    private static void accept(ParserSession session, LalrAction action, Token lookahead) {
        if (!session.input().atLastToken()) {
            throw new InternalException("Extra tokens exist beyond end of parsing. Current token: #%d of %d"
                    .formatted(session.input().index(), session.input().size()));
        }
        session.finish();
    }
}
