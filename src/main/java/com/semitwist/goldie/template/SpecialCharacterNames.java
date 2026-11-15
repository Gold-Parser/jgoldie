package com.semitwist.goldie.template;

import java.util.HashMap;
import java.util.Map;

/**
 * The words used in identifiers for punctuation characters, so that the terminal {@code '+'} becomes
 * {@code Symbol_Plus}. {@code Minus} and {@code Plus} are documented in the format description; the
 * other names follow the conventions of skeleton programs produced by the GOLD Parser Builder.
 */
final class SpecialCharacterNames {
    private static final Map<Integer, String> NAMES = new HashMap<>();

    static {
        String[][] pairs = {
            {"!", "Exclam"}, {"\"", "Quote"}, {"#", "Num"}, {"$", "Dollar"}, {"%", "Percent"}, {"&", "Amp"},
            {"'", "Apos"}, {"(", "Lparan"}, {")", "Rparan"}, {"*", "Times"}, {"+", "Plus"}, {",", "Comma"},
            {"-", "Minus"}, {".", "Dot"}, {"/", "Div"}, {":", "Colon"}, {";", "Semi"}, {"<", "Lt"},
            {"=", "Eq"}, {">", "Gt"}, {"?", "Question"}, {"@", "At"}, {"[", "Lbracket"}, {"\\", "Backslash"},
            {"]", "Rbracket"}, {"^", "Caret"}, {"`", "Accentgrave"}, {"{", "Lbrace"}, {"|", "Pipe"},
            {"}", "Rbrace"}, {"~", "Tilde"},
        };
        for (String[] pair : pairs) {
            NAMES.put(pair[0].codePointAt(0), pair[1]);
        }
    }

    private SpecialCharacterNames() {}

    /** A word for the character; characters without a special name become {@code U} plus their hex code. */
    static String of(int codePoint) {
        String name = NAMES.get(codePoint);
        return name != null ? name : "U" + Integer.toHexString(codePoint).toUpperCase();
    }
}
