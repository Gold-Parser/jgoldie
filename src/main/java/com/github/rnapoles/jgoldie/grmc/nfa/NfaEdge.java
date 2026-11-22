package com.github.rnapoles.jgoldie.grmc.nfa;

/**
 * An NFA transition on one character, or on nothing at all (an epsilon edge).
 *
 * @param charSetName the set the character came from, when known (used only for diagrams)
 */
public record NfaEdge(NfaState target, int input, String charSetName) {
    public static final int EPSILON = -1;

    public static NfaEdge epsilon(NfaState target) {
        return new NfaEdge(target, EPSILON, "");
    }

    public static NfaEdge on(NfaState target, int codePoint) {
        return new NfaEdge(target, codePoint, "");
    }

    public boolean isEpsilon() {
        return input == EPSILON;
    }
}
