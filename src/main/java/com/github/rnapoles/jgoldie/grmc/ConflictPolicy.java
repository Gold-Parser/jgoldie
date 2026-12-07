package com.github.rnapoles.jgoldie.grmc;

import java.util.Locale;

/** What the grammar compiler does with a grammar that has LALR conflicts. */
public enum ConflictPolicy {
    /** A conflict is an error and the grammar is not compiled. */
    STRICT,
    /** A shift/reduce conflict is resolved as shift; both kinds of conflict are only warnings (GOLD's behaviour). */
    SHIFT;

    /** @throws IllegalArgumentException for a name other than {@code strict} or {@code shift} (ignoring case) */
    public static ConflictPolicy parse(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "strict" -> STRICT;
            case "shift" -> SHIFT;
            default -> throw new IllegalArgumentException("--conflicts must be strict or shift, not '" + name + "'");
        };
    }
}
