package com.github.rnapoles.jgoldie.parser;

import com.github.rnapoles.jgoldie.exception.InternalException;
import com.github.rnapoles.jgoldie.exception.ParseException;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolDescriptions;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.token.TokenFactory;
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
    private Token lastShifted;
    private int shifts;

    ParserSession(Language lang, TokenFactory tokenFactory, SignificantTokenStream input) {
        this.lang = lang;
        this.tokenFactory = tokenFactory;
        this.input = input;
        this.state = lang.initialLalrState();
    }

    boolean isDone() { return done; }
    /** The last real token the parser consumed, or null. */
    Token lastShifted() { return lastShifted; }
    /** How many real tokens have been consumed so far. */
    int shiftCount() { return shifts; }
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

    /** The terminals (not the end of input) the current state has an action for, sorted like {@link #expectedTerminals}. */
    List<Symbol> expectedTerminalSymbols() {
        List<Symbol> symbols = new ArrayList<>();
        for (LalrAction action : lang.lalrState(state).actions()) {
            Symbol symbol = lang.symbol(action.symbolId());
            if (symbol.type() == SymbolType.TERMINAL && !symbols.contains(symbol)) {
                symbols.add(symbol);
            }
        }
        Comparator<Symbol> byDescription = Comparator.comparing(
                (Symbol s) -> SymbolDescriptions.of(s), String.CASE_INSENSITIVE_ORDER);
        symbols.sort(byDescription.thenComparing((Symbol s) -> SymbolDescriptions.of(s)));
        return symbols;
    }

    /** The states from the start of the parse to the current one; the last is the current state. */
    List<Integer> statePath() {
        List<Integer> path = new ArrayList<>(stateStack);
        path.add(state);
        return path;
    }

    /** How many tokens are on the stack (the most that {@link #popTo} can remove). */
    int stackSize() {
        return tokenStack.size();
    }

    /**
     * Whether the parser, after dropping {@code popped} tokens from the stack, could take these terminals one after
     * the other (reducing as needed) without error. The session itself is not changed. The last of them may be the
     * end of input, in which case reaching the accept action counts as success.
     */
    boolean wouldAccept(int popped, int... symbolIds) {
        List<Integer> path = statePath();
        path = new ArrayList<>(path.subList(0, path.size() - popped));
        for (int symbolId : symbolIds) {
            while (true) {
                int top = path.get(path.size() - 1);
                LalrAction action = lang.lalrState(top).actionFor(symbolId).orElse(null);
                if (action == null) {
                    return false;
                }
                switch (action.type()) {
                    case SHIFT -> {
                        path.add(action.target());
                    }
                    case ACCEPT -> {
                        return true;
                    }
                    case REDUCE -> {
                        Rule rule = lang.rule(action.target());
                        int size = rule.subSymbolIndices().size();
                        if (size >= path.size()) {
                            return false;
                        }
                        path.subList(path.size() - size, path.size()).clear();
                        int from = path.get(path.size() - 1);
                        LalrAction go = lang.lalrState(from).actionFor(rule.symbolIndex()).orElse(null);
                        if (go == null || go.type() != LalrActionType.GOTO) {
                            return false;
                        }
                        path.add(go.target());
                        continue;
                    }
                    default -> {
                        return false;
                    }
                }
                break;
            }
        }
        return true;
    }

    /** Drops {@code popped} tokens (and their states) from the stack; the tree being built is then incomplete. */
    void popTo(int popped) {
        if (popped <= 0) {
            return;
        }
        int keep = tokenStack.size() - popped;
        state = stateStack.get(keep);
        tokenStack.subList(keep, tokenStack.size()).clear();
        stateStack.subList(keep, stateStack.size()).clear();
    }

    /** Takes a token that is not in the input (an insertion): like a shift that leaves the input where it is. */
    void shiftSynthetic(Token token, int targetState) {
        tokenStack.add(token);
        stateStack.add(state);
        state = targetState;
    }

    Optional<LalrAction> actionFor(Token token) {
        return lang.lalrState(state).actionFor(token.symbol().id());
    }

    void shift(Token token, int targetState) {
        tokenStack.add(token);
        stateStack.add(state);
        input.consume();
        state = targetState;
        lastShifted = token;
        shifts++;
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
