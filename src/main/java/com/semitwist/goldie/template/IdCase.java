package com.semitwist.goldie.template;

import java.util.Locale;

/** How the words of a generated identifier are capitalised ({@code ##ID-CASE}). */
public enum IdCase {
    /** {@code Symbol_Add_Exp}: each word starts with a capital, the rest is lower case. */
    PROPER,
    /** {@code SYMBOL_ADD_EXP} */
    UPPER,
    /** {@code symbol_add_exp} */
    LOWER,
    /** Words keep the capitalisation they have in the grammar. */
    NONE;

    /** Parses the value of an {@code ##ID-CASE} tag, ignoring case ({@code Propercase}, {@code UPPERCASE}...). */
    public static IdCase parse(String text) {
        return switch (text.strip().toLowerCase(Locale.ROOT)) {
            case "propercase", "proper" -> PROPER;
            case "uppercase", "upper" -> UPPER;
            case "lowercase", "lower" -> LOWER;
            case "none" -> NONE;
            default -> throw new IllegalArgumentException(
                    "Unknown ID-CASE '%s' (expected ProperCase, Uppercase, Lowercase or None)".formatted(text));
        };
    }

    String apply(String word) {
        if (word.isEmpty()) {
            return word;
        }
        return switch (this) {
            case PROPER -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1).toLowerCase(Locale.ROOT);
            case UPPER -> word.toUpperCase(Locale.ROOT);
            case LOWER -> word.toLowerCase(Locale.ROOT);
            case NONE -> word;
        };
    }
}
