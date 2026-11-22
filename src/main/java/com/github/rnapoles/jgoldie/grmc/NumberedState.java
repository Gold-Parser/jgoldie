package com.github.rnapoles.jgoldie.grmc;

/** A node of a state graph that can be given a number by {@link StateNumbering}. */
public interface NumberedState<S extends NumberedState<S>> {
    /** The state's number, or -1 if it has not been numbered yet. */
    int id();

    void id(int id);

    /** The states reachable in one step, in a stable order. */
    Iterable<S> successors();
}
