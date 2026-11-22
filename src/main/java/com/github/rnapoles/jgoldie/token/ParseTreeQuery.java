package com.github.rnapoles.jgoldie.token;

import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Name-based queries over a parse tree, validated against the {@link Language} the tree came from.
 * Keeping this out of {@link Token} leaves tokens as plain data nodes.
 */
public final class ParseTreeQuery {
    private final Language language;

    public ParseTreeQuery(Language language) {
        this.language = Objects.requireNonNull(language, "language");
    }

    /**
     * Does {@code token} match {@code parentSymbol ::= subSymbols...}? For a terminal, pass its name and no
     * sub-symbols.
     *
     * @throws IllegalArgumentException if a name is unknown or ambiguous, or no such rule exists
     */
    public boolean matches(Token token, String parentSymbol, String... subSymbols) {
        requireUnambiguousSymbol(parentSymbol);
        boolean parentIsNonTerminal = language.symbolsNamed(parentSymbol).get(0).type() == SymbolType.NON_TERMINAL;
        boolean tokenIsNonTerminal = token.type() == SymbolType.NON_TERMINAL;

        if (tokenIsNonTerminal && parentIsNonTerminal) {
            return token.ruleId() == language.ruleIdOf(parentSymbol, subSymbols);
        }
        if (!tokenIsNonTerminal && !parentIsNonTerminal) {
            return subSymbols.length == 0 && parentSymbol.equals(token.name());
        }
        return false;
    }

    /** The {@code index}-th direct child whose symbol is named {@code symbolName}. */
    public Optional<Token> child(Token token, String symbolName, int index) {
        if (index < 0) {
            throw new IllegalArgumentException("index must not be negative");
        }
        requireValidSymbol(symbolName);
        int remaining = index;
        for (Token child : token.children()) {
            if (child.name().equals(symbolName) && remaining-- == 0) {
                return Optional.of(child);
            }
        }
        return Optional.empty();
    }

    public Optional<Token> child(Token token, String symbolName) {
        return child(token, symbolName, 0);
    }

    /** Follows a chain of first-matching children by symbol name. */
    public Optional<Token> path(Token token, String... symbolNames) {
        Optional<Token> current = Optional.of(token);
        for (String name : symbolNames) {
            if (current.isEmpty()) {
                break;
            }
            current = child(current.get(), name);
        }
        return current;
    }

    public Token requireChild(Token token, String symbolName, int index) {
        return child(token, symbolName, index).orElseThrow(
                () -> new IllegalStateException("Doesn't exist: child \"%s\" #%d".formatted(symbolName, index)));
    }

    public Token requirePath(Token token, String... symbolNames) {
        return path(token, symbolNames).orElseThrow(
                () -> new IllegalStateException("Doesn't exist: path " + List.of(symbolNames)));
    }

    private void requireValidSymbol(String symbolName) {
        if (!language.isSymbolNameValid(symbolName)) {
            throw new IllegalArgumentException("'%s' is not a valid symbol name".formatted(symbolName));
        }
    }

    private void requireUnambiguousSymbol(String symbolName) {
        if (language.isSymbolNameAmbiguous(symbolName)) {
            throw new IllegalArgumentException(
                    "Symbol '%s' is ambiguous, it could be any of the following types: %s"
                            .formatted(symbolName, language.symbolTypesOf(symbolName)));
        }
        requireValidSymbol(symbolName);
    }
}
