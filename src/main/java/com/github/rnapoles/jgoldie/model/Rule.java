package com.github.rnapoles.jgoldie.model;

import java.util.List;

/** A grammar production: {@code symbolIndex ::= subSymbolIndices...}. */
public record Rule(int symbolIndex, List<Integer> subSymbolIndices) {
    public Rule {
        subSymbolIndices = List.copyOf(subSymbolIndices);
    }

    public boolean isEmpty() {
        return subSymbolIndices.isEmpty();
    }
}
