package com.github.rnapoles.jgoldie.grmc;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/** Numbers the states of a graph in depth-first pre-order, the way the original compiler does. */
public final class StateNumbering {

    private StateNumbering() {}

    /**
     * Gives every state reachable from {@code start} an id (0 for {@code start}).
     * Uses an explicit stack, so very deep graphs cannot overflow the call stack.
     *
     * @return the states, indexed by their new ids
     */
    public static <S extends NumberedState<S>> List<S> assign(S start) {
        List<S> ordered = new ArrayList<>();
        start.id(0);
        ordered.add(start);

        Deque<Iterator<S>> stack = new ArrayDeque<>();
        stack.push(start.successors().iterator());
        while (!stack.isEmpty()) {
            S unnumbered = nextUnnumbered(stack.peek());
            if (unnumbered == null) {
                stack.pop();
            } else {
                unnumbered.id(ordered.size());
                ordered.add(unnumbered);
                stack.push(unnumbered.successors().iterator());
            }
        }
        return ordered;
    }

    private static <S extends NumberedState<S>> S nextUnnumbered(Iterator<S> successors) {
        while (successors.hasNext()) {
            S candidate = successors.next();
            if (candidate.id() == -1) {
                return candidate;
            }
        }
        return null;
    }
}
