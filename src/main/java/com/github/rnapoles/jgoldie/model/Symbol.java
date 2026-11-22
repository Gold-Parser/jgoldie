package com.github.rnapoles.jgoldie.model;

import java.util.Objects;

/**
 * A grammar symbol. Non-terminal names include their angle brackets, e.g. {@code "<Add Exp>"}.
 * The {@code id} is the symbol's index in the language's symbol table.
 */
public record Symbol(String name, SymbolType type, int id) {
    public Symbol {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
    }
}
