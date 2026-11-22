package com.github.rnapoles.jgoldie.token;

/**
 * How a token is turned back into text. Each constant is a strategy backed by a {@link TokenVisitor}.
 */
public enum TokenToStringMode {
    /** Only terminal content, with no separators; whitespace, error and comment tokens are omitted. */
    COMPACT(new TokenTextRenderers.Compact()),

    /** Like {@code COMPACT}, but separates every token with a single space. */
    COMPACT_WITH_SPACES(new TokenTextRenderers.CompactWithSpaces()),

    /**
     * Like {@code COMPACT}, but inserts a space where two adjacent tokens would otherwise fuse into one
     * word (both sides are ASCII letters, digits or underscores). This is the default.
     */
    SMART(new TokenTextRenderers.Smart()),

    /** Every token's raw content, including whitespace, error and comment tokens present in the tree. */
    FULL(new TokenTextRenderers.Full());

    private final TokenVisitor<String> renderer;

    TokenToStringMode(TokenVisitor<String> renderer) {
        this.renderer = renderer;
    }

    String render(Token token) {
        return token.accept(renderer);
    }
}
