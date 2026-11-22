package com.github.rnapoles.jgoldie.grmc.lalr;

import java.util.Arrays;

/** Identifies a set of LR(0) items (by rule and marker position) so equal kernels can be found quickly. */
final class ItemSetKey {
    private final long[] items;
    private final int hash;

    /** @param items {@code (ruleId << 32) | marker} for each item, in any order */
    ItemSetKey(long[] items) {
        long[] sorted = items.clone();
        Arrays.sort(sorted);
        this.items = sorted;
        this.hash = Arrays.hashCode(sorted);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ItemSetKey other && hash == other.hash && Arrays.equals(items, other.items);
    }

    @Override
    public int hashCode() {
        return hash;
    }
}
