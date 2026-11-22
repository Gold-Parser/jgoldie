package com.github.rnapoles.jgoldie.model;

import java.util.List;

/** A state of the lexer DFA. {@code acceptSymbolIndex} is meaningful only if {@code accept}. */
public record DfaState(boolean accept, int acceptSymbolIndex, List<DfaEdge> edges) {
    public DfaState {
        edges = List.copyOf(edges);
    }
}
