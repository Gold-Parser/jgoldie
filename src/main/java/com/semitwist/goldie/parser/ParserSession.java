package com.semitwist.goldie.parser;

import com.semitwist.goldie.exception.InternalException;
import com.semitwist.goldie.exception.ParseException;
import com.semitwist.goldie.model.Language;
import com.semitwist.goldie.model.LalrAction;
import com.semitwist.goldie.model.LalrActionType;
import com.semitwist.goldie.model.Rule;
import com.semitwist.goldie.model.Symbol;
import com.semitwist.goldie.model.SymbolDescriptions;
import com.semitwist.goldie.model.SymbolType;
import com.semitwist.goldie.token.Token;
import com.semitwist.goldie.token.TokenFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** The mutable state of one parse (stacks, current LALR state, input cursor) and the primitive moves on it. */
final class ParserSession {
    private final Language lang;
    private final TokenFactory tokenFactory;
    private final SignificantTokenStream input;
    private final List<Token> tokenStack = new ArrayList<>();
    private final List<Integer> stateStack = new ArrayList<>();
    private final List<Integer> rulesUsed = new ArrayList<>();
    private int state;
    private boolean done;

    ParserSession(Language lang, TokenFactory tokenFactory, SignificantTokenStream input) {
        this.lang = lang;
        this.tokenFactory = tokenFactory;
        this.input = input;
        this.state = lang.initialLalrState();
    }

    boolean isDone() { return done; }
    void finish() { done = true; }
    SignificantTokenStream input() { return input; }

    /**
     * What the parser could accept in its current state, for an error message: every terminal with a shift, reduce or
     * accept action, sorted by how it is written (so the message does not depend on how symbols happen to be
     * numbered) with the end of input last.
     */
    List<String> expectedTerminals() {
        Set<String> terminals = new TreeSet<>(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()));
        boolean endOfInput = false;
        for (LalrAction action : lang.lalrState(state).actions()) {
            Symbol symbol = lang.symbol(action.symbolId());
            if (symbol.type() == SymbolType.EOF) {
                endOfInput = true;
            } else if (symbol.type() == SymbolType.TERMINAL) {
                terminals.add(SymbolDescriptions.of(symbol));
            }
        }
        List<String> expected = new ArrayList<>(terminals);
        if (endOfInput) {
            expected.add("end of input");
        }
        return expected;
    }

    Optional<LalrAction> actionFor(Token token) {
        return lang.lalrState(state).actionFor(token.symbol().id());
    }

    void shift(Token token, int targetState) {
        tokenStack.add(token);
        stateStack.add(state);
        input.consume();
        state = targetState;
    }

    void reduce(int ruleId) {
        Rule rule = lang.rule(ruleId);
        int size = rule.subSymbolIndices().size();
        if (tokenStack.size() < size) {
            throw new InternalException(
                    "Tried to reduce more tokens than exist on the stack. Have %d, need %d, rule #%d"
                            .formatted(tokenStack.size(), size, ruleId));
        }
        rulesUsed.add(ruleId);

        List<Token> reduced = List.of();
        if (size > 0) {
            int start = tokenStack.size() - size;
            reduced = List.copyOf(tokenStack.subList(start, tokenStack.size()));
            tokenStack.subList(start, tokenStack.size()).clear();
            state = stateStack.get(start);
            stateStack.subList(start, stateStack.size()).clear();
        }
        verifyMatchesRule(reduced, rule);

        Token parent = tokenFactory.createNonTerminal(lang.symbol(rule.symbolIndex()), reduced, ruleId);
        tokenStack.add(parent);
        stateStack.add(state);
        state = gotoStateFor(parent);

        if (tokenStack.size() != stateStack.size()) {
            throw new InternalException("tokenStack[%d] and stateStack[%d] sizes out of sync."
                    .formatted(tokenStack.size(), stateStack.size()));
        }
    }

    private void verifyMatchesRule(List<Token> reduced, Rule rule) {
        for (int i = 0; i < reduced.size(); i++) {
            int expected = rule.subSymbolIndices().get(i);
            if (reduced.get(i).symbol().id() != expected) {
                throw new InternalException("Reduced token #%d does not match rule. Expected \"%s\", Actual \"%s\""
                        .formatted(i, lang.symbol(expected).name(), reduced.get(i).name()));
            }
        }
    }

    private int gotoStateFor(Token parent) {
        LalrAction action = actionFor(parent)
                .orElseThrow(() -> new ParseException("Couldn't find appropriate goto after reduction."));
        if (action.type() != LalrActionType.GOTO) {
            throw new InternalException("After reduction, found action type %s instead of goto."
                    .formatted(action.type().displayName()));
        }
        return action.target();
    }

    /** Checks the end-of-parse invariants and returns the finished tree. */
    ParseTree result() {
        if (tokenStack.size() != 1) {
            throw new InternalException("At end of parsing, length of token stack is %d, expected 1."
                    .formatted(tokenStack.size()));
        }
        Token root = tokenStack.get(0);
        if (root.symbol().id() != lang.startSymbolIndex()) {
            throw new InternalException("At end of parsing, parse tree root is wrong symbol: '%s', expected '%s'"
                    .formatted(root.name(), lang.startSymbol().name()));
        }
        return new ParseTree(root, rulesUsed);
    }
}
