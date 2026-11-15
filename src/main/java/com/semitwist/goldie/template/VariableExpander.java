package com.semitwist.goldie.template;

import java.util.Optional;

/**
 * Replaces {@code %Name%} and {@code %Name.Modifier%} with variable values.
 *
 * <p>Templates are full of code in which {@code %} means something else (printf formats such as
 * {@code "%s at line %d"}, modulus operators), so a {@code %...%} that is not a known variable is left exactly
 * as written, and it never swallows the {@code %} that begins a real variable that follows it.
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

    private static boolean isNameChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '.';
    }
}
