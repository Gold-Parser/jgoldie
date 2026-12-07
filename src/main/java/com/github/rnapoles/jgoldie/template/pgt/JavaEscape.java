package com.github.rnapoles.jgoldie.template.pgt;

/**
 * Escapes text so it can be placed inside a Java string or character literal, or a comment, without changing meaning.
 *
 * <p>Backslashes are doubled, which also defuses {@code \u0041}: Java turns unicode escapes into characters before it
 * reads the program, but not when the backslash is preceded by another one. Quotes, apostrophes and the usual control
 * characters get their short escapes, other control characters become three-digit octal escapes (a {@code \}{@code u}
 * escape would be translated too early to protect a line break), and everything outside printable ASCII becomes a
 * {@code \}{@code uXXXX} escape so that the generated file compiles whatever encoding the compiler assumes.
 */
public final class JavaEscape {

    private JavaEscape() {}

    public static String apply(String text) {
        StringBuilder sb = new StringBuilder(text.length() + 8);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"' -> sb.append("\\\"");
                case '\'' -> sb.append("\\'");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20 || c == 0x7F) {
                        sb.append(String.format("\\%03o", (int) c));
                    } else if (c > 0x7E) {
                        sb.append(String.format("\\u%04X", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
