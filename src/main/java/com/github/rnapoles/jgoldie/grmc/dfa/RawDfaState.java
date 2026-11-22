package com.github.rnapoles.jgoldie.grmc.dfa;

import com.github.rnapoles.jgoldie.grmc.NumberedState;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A DFA state while it is being constructed: the NFA states it stands for and its transitions by character. */
public final class RawDfaState implements NumberedState<RawDfaState> {
    private final int[] nfaStateIds;
    private final Map<RawDfaState, IntList> inputsByTarget = new LinkedHashMap<>();
    private final List<DfaEdge> finalEdges = new ArrayList<>();
    private final List<Integer> ambiguousAcceptIds = new ArrayList<>();
    private int id = -1;
    private int acceptSymbolId = -1;
    private String acceptSymbolName = "";

    /** A growable list of ints. */
    static final class IntList {
        private int[] values = new int[4];
        private int size;

        void add(int value) {
            if (size == values.length) {
                values = Arrays.copyOf(values, size * 2);
            }
            values[size++] = value;
        }

        int[] toArray() {
            return Arrays.copyOf(values, size);
        }
    }

    RawDfaState(int[] nfaStateIds) {
        this.nfaStateIds = nfaStateIds;
    }

    int[] nfaStateIds() { return nfaStateIds; }
    Map<RawDfaState, IntList> inputsByTarget() { return inputsByTarget; }
    List<Integer> ambiguousAcceptIds() { return ambiguousAcceptIds; }

    public int acceptSymbolId() { return acceptSymbolId; }
    public String acceptSymbolName() { return acceptSymbolName; }

    void accept(int symbolId, String symbolName) {
        this.acceptSymbolId = symbolId;
        this.acceptSymbolName = symbolName;
    }

    /** Transitions as (character-set index, target) pairs; available after the table has been generated. */
    public List<DfaEdge> finalEdges() { return finalEdges; }

    /** The characters that lead to {@code target}, in ascending order. */
    public int[] inputsTo(RawDfaState target) {
        IntList inputs = inputsByTarget.get(target);
        return inputs == null ? new int[0] : inputs.toArray();
    }

    @Override public int id() { return id; }
    @Override public void id(int id) { this.id = id; }

    @Override
    public Iterable<RawDfaState> successors() {
        return inputsByTarget.keySet();
    }
}
