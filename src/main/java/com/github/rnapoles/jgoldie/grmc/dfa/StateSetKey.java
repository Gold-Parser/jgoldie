package com.github.rnapoles.jgoldie.grmc.dfa;

import java.util.Arrays;

/** A sorted set of NFA state ids, usable as a hash-map key. */
final class StateSetKey {
    private final int[] ids;
    private final int hash;

    StateSetKey(int[] ids) {
        this.ids = ids;
        this.hash = Arrays.hashCode(ids);
    }

    int[] ids() {
        return ids;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof StateSetKey other && hash == other.hash && Arrays.equals(ids, other.ids);
    }

    @Override
    public int hashCode() {
        return hash;
    }
}
