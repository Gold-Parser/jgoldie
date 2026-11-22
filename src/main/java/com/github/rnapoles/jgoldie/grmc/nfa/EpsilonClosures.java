package com.github.rnapoles.jgoldie.grmc.nfa;

import java.util.Arrays;
import java.util.List;

/**
 * Computes (and remembers) which NFA states can be reached from a state without consuming input.
 * States must already be numbered; results are sorted arrays of state ids.
 */
public final class EpsilonClosures {
    private final List<NfaState> states;
    private final int[][] cache;
    private final int[] visitedStamp;
    private int stamp;

    public EpsilonClosures(List<NfaState> states) {
        this.states = states;
        this.cache = new int[states.size()][];
        this.visitedStamp = new int[states.size()];
    }

    /** The states reachable from {@code stateId} for free, including itself, sorted by id. */
    public int[] of(int stateId) {
        int[] cached = cache[stateId];
        if (cached == null) {
            cached = computeFor(new int[] {stateId});
            cache[stateId] = cached;
        }
        return cached;
    }

    /** The union of the closures of the given states, sorted by id without duplicates. */
    public int[] ofAll(int[] stateIds) {
        if (stateIds.length == 1) {
            return of(stateIds[0]);
        }
        return computeFor(stateIds);
    }

    private int[] computeFor(int[] startIds) {
        stamp++;
        int[] found = new int[16];
        int count = 0;
        int[] todo = new int[16];
        int todoSize = 0;

        for (int id : startIds) {
            if (visitedStamp[id] != stamp) {
                visitedStamp[id] = stamp;
                found = grow(found, count);
                found[count++] = id;
                todo = grow(todo, todoSize);
                todo[todoSize++] = id;
            }
        }
        while (todoSize > 0) {
            NfaState state = states.get(todo[--todoSize]);
            for (NfaEdge edge : state.edges()) {
                int target = edge.target().id();
                if (edge.isEpsilon() && visitedStamp[target] != stamp) {
                    visitedStamp[target] = stamp;
                    found = grow(found, count);
                    found[count++] = target;
                    todo = grow(todo, todoSize);
                    todo[todoSize++] = target;
                }
            }
        }
        int[] result = Arrays.copyOf(found, count);
        Arrays.sort(result);
        return result;
    }

    private static int[] grow(int[] array, int used) {
        return used < array.length ? array : Arrays.copyOf(array, array.length * 2);
    }
}
