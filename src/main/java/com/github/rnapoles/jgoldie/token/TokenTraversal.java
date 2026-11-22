package com.github.rnapoles.jgoldie.token;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.function.Predicate;

/**
 * Pre-order, lazily evaluated traversal of a token's descendants (Iterator pattern).
 * Call {@link #skipChildren()} right after {@link #next()} to avoid descending into the returned token.
 */
public final class TokenTraversal implements Iterator<Token>, Iterable<Token> {
    private final Deque<Iterator<Token>> stack = new ArrayDeque<>();
    private final Predicate<Token> predicate;
    private Token pending;
    private Iterator<Token> lastFrame;

    TokenTraversal(Token start, Predicate<Token> predicate) {
        this.predicate = predicate;
        stack.push(start.children().iterator());
    }

    @Override
    public boolean hasNext() {
        while (pending == null && !stack.isEmpty()) {
            Iterator<Token> frame = stack.peek();
            if (!frame.hasNext()) {
                stack.pop();
                continue;
            }
            Token candidate = frame.next();
            if (predicate.test(candidate)) {
                pending = candidate;
            }
        }
        return pending != null;
    }

    @Override
    public Token next() {
        if (!hasNext()) {
            throw new NoSuchElementException();
        }
        Token token = pending;
        pending = null;
        lastFrame = null;
        if (!token.children().isEmpty()) {
            lastFrame = token.children().iterator();
            stack.push(lastFrame);
        }
        return token;
    }

    /** Skips the children of the token most recently returned by {@link #next()}. */
    public void skipChildren() {
        if (pending != null) {
            throw new IllegalStateException("skipChildren() must be called before hasNext()");
        }
        if (lastFrame != null && stack.peek() == lastFrame) {
            stack.pop();
        }
        lastFrame = null;
    }

    /** A traversal is its own single-use iterator. */
    @Override
    public Iterator<Token> iterator() {
        return this;
    }
}
