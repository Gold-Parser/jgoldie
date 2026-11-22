package com.github.rnapoles.jgoldie.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A state of the LALR parse table. Lookup by symbol is O(1); the first action listed for a symbol wins. */
public final class LalrState {
    private final List<LalrAction> actions;
    private final Map<Integer, LalrAction> bySymbolId;

    public LalrState(List<LalrAction> actions) {
        this.actions = List.copyOf(actions);
        this.bySymbolId = new HashMap<>();
        for (LalrAction action : this.actions) {
            bySymbolId.putIfAbsent(action.symbolId(), action);
        }
    }

    public List<LalrAction> actions() {
        return actions;
    }

    public Optional<LalrAction> actionFor(int symbolId) {
        return Optional.ofNullable(bySymbolId.get(symbolId));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof LalrState other && actions.equals(other.actions);
    }

    @Override
    public int hashCode() {
        return actions.hashCode();
    }

    @Override
    public String toString() {
        return "LalrState" + actions;
    }
}
