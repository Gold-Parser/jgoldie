package com.semitwist.goldie.template;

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
 * <p>{@code Camelcase} is accepted (so a template that asks for it does not silently misbehave in a
 * surprising way) but is not yet distinguished from {@link #NONE}: true camelCase needs to know whether a
 * word is the first one, which {@link IdentifierGenerator}'s per-word {@link #apply} does not know. Giving
 * it real support belongs in {@code IdentifierGenerator}, not here.
 */
public enum IdCase {
    /** {@code Symbol_Add_Exp}: each word starts with a capital, the rest is lower case. */
    PROPER,
    /** {@code SYMBOL_ADD_EXP} */
    UPPER,
    /** {@code symbol_add_exp} */
    LOWER,
    /** Words keep the capitalisation they have in the grammar; also what an unrecognised value falls back to. */
    NONE;

    /**
     * Parses the value of an {@code ##ID-CASE} tag, case-insensitively. Never throws: a value this doesn't
     * recognise (including {@code Camelcase}, not yet supported — see the class documentation) becomes
     * {@link #NONE}, exactly as GOLD Parser Builder's own parser silently falls back to {@code AsIs}.
     */
    public static IdCase parse(String text) {
        return switch (text.strip().toLowerCase(Locale.ROOT)) {
            case "propercase", "pascalcase", "proper" -> PROPER;
            case "uppercase", "upper" -> UPPER;
            case "lowercase", "lower" -> LOWER;
            default -> NONE;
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
