package com.semitwist.goldie.template;

import java.util.List;

/** The generated identifier of every symbol and every rule, indexed by table position. */
record Identifiers(List<String> symbols, List<String> rules) {
    Identifiers {
        symbols = List.copyOf(symbols);
        rules = List.copyOf(rules);
    }

    int longestSymbol() {
        return symbols.stream().mapToInt(String::length).max().orElse(0);
    }

    int longestRule() {
        return rules.stream().mapToInt(String::length).max().orElse(0);
    }
}
