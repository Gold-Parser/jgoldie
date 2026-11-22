package com.github.rnapoles.jgoldie.grmc.nfa;

import com.github.rnapoles.jgoldie.grmc.NumberedState;
import java.util.ArrayList;
import java.util.List;

/** A state of the lexer NFA. */
public final class NfaState implements NumberedState<NfaState> {
    private final List<NfaEdge> edges = new ArrayList<>();
    private int id = -1;
    private int acceptSymbolId = -1;
    private String acceptSymbolName = "";

    public List<NfaEdge> edges() { return edges; }
    public void addEdge(NfaEdge edge) { edges.add(edge); }

    /** The terminal recognised on reaching this state, or -1 if it is not an accepting state. */
    public int acceptSymbolId() { return acceptSymbolId; }
    public String acceptSymbolName() { return acceptSymbolName; }

    public void accept(int symbolId, String symbolName) {
        this.acceptSymbolId = symbolId;
        this.acceptSymbolName = symbolName;
    }

    @Override public int id() { return id; }
    @Override public void id(int id) { this.id = id; }

    @Override
    public Iterable<NfaState> successors() {
        return () -> edges.stream().map(NfaEdge::target).iterator();
    }
}
