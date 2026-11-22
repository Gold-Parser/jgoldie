package com.github.rnapoles.jgoldie.exception;

import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.token.TokenToStringMode;
import java.util.List;

/**
 * The parser met a token its LALR table has no action for. When the parser knows what it could have accepted
 * instead, the message ends with it:
 * {@code f.calc(1:6): Unexpected /: '/'. Expected: '-', '(', Number}.
 */
public class UnexpectedTokenException extends ParseException {
    private static final long serialVersionUID = 1L;

    static final int MAX_LISTED = 10;

    private final transient Token token;
    private final String[] expected;

    public UnexpectedTokenException(Token token) {
        this(token, List.of());
    }

    /**
     * @param expected descriptions of the tokens that would have been accepted, in the order to show them;
     *                 empty if unknown
     */
    public UnexpectedTokenException(Token token, List<String> expected) {
        super(message(token, expected));
        this.token = token;
        this.expected = expected.toArray(new String[0]);
    }

    private static String message(Token token, List<String> expected) {
        String text = "%s(%d:%d): Unexpected %s: '%s'".formatted(
                token.file(), token.line(), token.column(), token.name(), token.toString(TokenToStringMode.FULL));
        if (expected.isEmpty()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text).append(". Expected: ");
        sb.append(String.join(", ", expected.subList(0, Math.min(expected.size(), MAX_LISTED))));
        if (expected.size() > MAX_LISTED) {
            sb.append(", ... (").append(expected.size() - MAX_LISTED).append(" more)");
        }
        return sb.toString();
    }

    public Token token() {
        return token;
    }

    /**
     * Descriptions of everything the parser could have accepted here, such as {@code '('}, {@code Number} or
     * {@code end of input}; empty if unknown. Unlike the message, this list is not shortened.
     */
    public List<String> expected() {
        return List.of(expected);
    }
}
