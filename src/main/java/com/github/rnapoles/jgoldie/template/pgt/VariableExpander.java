package com.github.rnapoles.jgoldie.template.pgt;

import java.util.Optional;

/**
 * Replaces {@code %Name%} and {@code %Name.Modifier%} with variable values.
 *
 * <ul>
 *   <li>{@code %%} is a literal {@code %}. This is the real tool's escape (its {@code TemplateText.Write}
 *       prints a single {@code %} when the text between two percent signs is blank), and it is the same
 *       convention as C's {@code printf}. No bundled template contains a stand-alone {@code %%}; they only
 *       have adjacent variables such as {@code %Index%%Delimiter%}, which read left to right as before.
 *   <li>{@code %COL:n%} pads with spaces up to column {@code n} (counted from the last line break of the
 *       output so far); it inserts nothing when the output is already at or beyond that column.
 *   <li><b>Intentional difference:</b> the real tool consumes every {@code %...%}, replacing an unknown name
 *       with nothing. Templates are full of code in which {@code %} means something else (printf formats such as
 *       {@code "%s at line %d"}, modulus operators), so a {@code %...%} that is not a known variable is
 *       instead left exactly as written, and it never swallows the {@code %} that begins a real variable
 *       that follows it.
 * </ul>
 */
final class VariableExpander {

    private VariableExpander() {}

    static String expand(String text, VariableScope scope) {
        if (text.indexOf('%') < 0) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length() + 16);
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c != '%') {
                out.append(c);
                i++;
                continue;
            }
            if (i + 1 < text.length() && text.charAt(i + 1) == '%') {
                out.append('%');
                i += 2;
                continue;
            }
            int colEnd = columnDirectiveEnd(text, i);
            if (colEnd > 0) {
                int target = Integer.parseInt(text.substring(i + 5, colEnd));
                out.append(" ".repeat(Math.max(0, target - currentColumn(out))));
                i = colEnd + 1;
                continue;
            }
            int end = i + 1;
            while (end < text.length() && isNameChar(text.charAt(end))) {
                end++;
            }
            Optional<String> value = Optional.empty();
            if (end > i + 1 && end < text.length() && text.charAt(end) == '%') {
                value = scope.lookup(text.substring(i + 1, end));
            }
            if (value.isPresent()) {
                out.append(value.get());
                i = end + 1;
            } else {
                out.append('%');
                i++;
            }
        }
        return out.toString();
    }

    /** If {@code text} has {@code %COL:digits%} at {@code start}, the index of its closing percent sign, else -1. */
    private static int columnDirectiveEnd(String text, int start) {
        if (!text.regionMatches(true, start + 1, "COL:", 0, 4)) {
            return -1;
        }
        int end = start + 5;
        while (end < text.length() && text.charAt(end) >= '0' && text.charAt(end) <= '9') {
            end++;
        }
        boolean wellFormed = end > start + 5 && end < text.length() && text.charAt(end) == '%' && end - start - 5 <= 6;
        return wellFormed ? end : -1;
    }

    private static int currentColumn(StringBuilder out) {
        int lastBreak = Math.max(out.lastIndexOf("\n"), out.lastIndexOf("\r"));
        return out.length() - lastBreak - 1;
    }

    private static boolean isNameChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '.';
    }
}
