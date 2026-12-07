package com.github.rnapoles.jgoldie.template.pgt;

import java.util.Locale;

/**
 * How the words of a generated identifier are capitalised ({@code ##ID-CASE}).
 *
 * <p>GOLD Parser Builder's own {@code GetTypeCase} (read from the project's decompiled reference,
 * {@code ProgramTemplate.cs}) recognises {@code Uppercase}, {@code Lowercase}, {@code Propercase} (also
 * spelled {@code Pascalcase}) and {@code Camelcase}, and treats <em>any other value, including an unset
 * tag, as {@code AsIs}, without ever reporting an error</em>. {@link #parse} matches that: it never throws,
 * and falls back to {@link #NONE} (the equivalent of {@code AsIs}) for anything it does not recognise.
 * The short forms ({@code Proper}, {@code Upper}, {@code Lower}, {@code None}) are this project's own
 * convenience aliases, kept alongside the authoritative spellings.
 *
 * <p>{@code Camelcase} is {@link #CAMEL}: the first word of the identifier (the prefix, when there is one) is
 * lower case and every later word is capitalised like {@link #PROPER}, which is why capitalising needs to know
 * the word's position ({@link #apply(String, boolean)}).
 */
public enum IdCase {
    /** {@code Symbol_Add_Exp}: each word starts with a capital, the rest is lower case. */
    PROPER,
    /** {@code symbol_Add_Exp}: like {@link #PROPER} except that the first word is entirely lower case. */
    CAMEL,
    /** {@code SYMBOL_ADD_EXP} */
    UPPER,
    /** {@code symbol_add_exp} */
    LOWER,
    /** Words keep the capitalisation they have in the grammar; also what an unrecognised value falls back to. */
    NONE;

    /**
     * Parses the value of an {@code ##ID-CASE} tag, case-insensitively. Never throws: a value this doesn't
     * recognise becomes {@link #NONE}, exactly as GOLD Parser Builder's own parser silently falls back to {@code AsIs}.
     */
    public static IdCase parse(String text) {
        return switch (text.strip().toLowerCase(Locale.ROOT)) {
            case "propercase", "pascalcase", "proper" -> PROPER;
            case "camelcase", "camel" -> CAMEL;
            case "uppercase", "upper" -> UPPER;
            case "lowercase", "lower" -> LOWER;
            default -> NONE;
        };
    }

    /** Capitalises a word that is not the first of its identifier. */
    public String apply(String word) {
        return apply(word, false);
    }

    /** Capitalises a word; only {@link #CAMEL} cares whether it is the first word of the identifier. */
    public String apply(String word, boolean firstWord) {
        if (word.isEmpty()) {
            return word;
        }
        return switch (this) {
            case CAMEL -> firstWord
                    ? word.toLowerCase(Locale.ROOT)
                    : word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1).toLowerCase(Locale.ROOT);
            case PROPER -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1).toLowerCase(Locale.ROOT);
            case UPPER -> word.toUpperCase(Locale.ROOT);
            case LOWER -> word.toLowerCase(Locale.ROOT);
            case NONE -> word;
        };
    }
}
