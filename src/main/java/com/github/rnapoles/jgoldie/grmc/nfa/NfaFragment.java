package com.github.rnapoles.jgoldie.grmc.nfa;

import com.github.rnapoles.jgoldie.grmc.ast.Kleene;

/**
 * A piece of NFA with one entry and one exit, built up with Thompson's construction.
 * The fragment with no states at all ({@link #EMPTY}) is the identity for serial joining.
 */
public record NfaFragment(NfaState start, NfaState end) {

    public static final NfaFragment EMPTY = new NfaFragment(null, null);

    public boolean isEmpty() {
        return start == null;
    }

    /** A fragment with no transitions between its start and end states yet. */
    public static NfaFragment open() {
        return new NfaFragment(new NfaState(), new NfaState());
    }

    /** A fragment that consumes exactly one character (or nothing, for epsilon). */
    public static NfaFragment closed(int input) {
        NfaFragment fragment = open();
        fragment.start.addEdge(new NfaEdge(fragment.end, input, ""));
        return fragment;
    }

    /** {@code a} followed by {@code b}. */
    public static NfaFragment serial(NfaFragment a, NfaFragment b) {
        if (a.isEmpty()) {
            return b;
        }
        if (b.isEmpty()) {
            return a;
        }
        a.end.addEdge(NfaEdge.epsilon(b.start));
        return new NfaFragment(a.start, b.end);
    }

    /** Either {@code a} or {@code b}, joined at both ends. */
    public static NfaFragment alternative(NfaFragment a, NfaFragment b) {
        return parallel(a, b, true);
    }

    /** Branches {@code b}'s start off {@code a}'s start only; the tails stay separate. */
    public static NfaFragment branchHeads(NfaFragment a, NfaFragment b) {
        return parallel(a, b, false);
    }

    private static NfaFragment parallel(NfaFragment a, NfaFragment b, boolean joinTails) {
        if (a.isEmpty() && b.isEmpty()) {
            return open();
        }
        if (a.isEmpty()) {
            return parallel(open(), b, joinTails);
        }
        if (b.isEmpty()) {
            return parallel(open(), a, joinTails);
        }
        a.start.addEdge(NfaEdge.epsilon(b.start));
        if (joinTails) {
            b.end.addEdge(NfaEdge.epsilon(a.end));
        }
        return a;
    }

    /** Makes the fragment optional and/or repeatable. */
    public NfaFragment repeated(Kleene kleene) {
        if (isEmpty()) {
            return this;
        }
        boolean optional = kleene == Kleene.ZERO_OR_ONE || kleene == Kleene.ZERO_OR_MORE;
        boolean repeating = kleene.repeats();
        if (optional) {
            start.addEdge(NfaEdge.epsilon(end));
        }
        if (repeating) {
            end.addEdge(NfaEdge.epsilon(start));
        }
        return this;
    }
}
