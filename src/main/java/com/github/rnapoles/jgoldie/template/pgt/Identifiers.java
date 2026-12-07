package com.github.rnapoles.jgoldie.template.pgt;

import java.util.List;

/** The generated identifier of every symbol and every rule, indexed by table position. */
public record Identifiers(List<String> symbols, List<String> rules) {
    public Identifiers {
        symbols = List.copyOf(symbols);
        rules = List.copyOf(rules);
    }

    public int longestSymbol() {
        return symbols.stream().mapToInt(String::length).max().orElse(0);
    }

    public int longestRule() {
        return rules.stream().mapToInt(String::length).max().orElse(0);
    }
}
