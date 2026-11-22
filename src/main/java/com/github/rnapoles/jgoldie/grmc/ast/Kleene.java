package com.github.rnapoles.jgoldie.grmc.ast;

/** How often a regular-expression item may repeat. */
public enum Kleene {
    ONE, ONE_OR_MORE, ZERO_OR_ONE, ZERO_OR_MORE;

    /** True for the "many" forms ({@code +} and {@code *}). */
    public boolean repeats() {
        return this == ONE_OR_MORE || this == ZERO_OR_MORE;
    }
}
