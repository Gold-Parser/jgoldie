package com.github.rnapoles.jgoldie.grmc.nfa;

import java.util.ArrayList;
import java.util.List;

/**
 * A rule saying that certain characters are interchangeable (upper/lower case, or Windows-1252 vs Unicode).
 * Applying it adds an extra edge for the counterpart of every character that has one.
 */
public interface CharacterMapping {

    /** @return the character equivalent to {@code codePoint} (never {@code codePoint} itself), or {@link #NONE} */
    int counterpart(int codePoint);

    /** Returned by {@link #counterpart} when there is none. */
    int NONE = -1;

    /** Adds the counterpart edges to every state. */
    default void applyTo(List<NfaState> states) {
        for (NfaState state : states) {
            List<NfaEdge> additions = new ArrayList<>();
            for (NfaEdge edge : state.edges()) {
                if (edge.isEpsilon()) {
                    continue;
                }
                int other = counterpart(edge.input());
                if (other != NONE && other != edge.input()) {
                    additions.add(new NfaEdge(edge.target(), other, edge.charSetName()));
                }
            }
            additions.forEach(state::addEdge);
        }
    }
}
