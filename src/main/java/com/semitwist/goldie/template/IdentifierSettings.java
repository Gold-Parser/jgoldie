package com.semitwist.goldie.template;

/**
 * Everything that influences how identifiers are generated (usable as a cache key): the capitalisation of each
 * word, the separator between words, and the prefix of symbol and of rule identifiers.
 */
public record IdentifierSettings(IdCase idCase, String separator, String symbolPrefix, String rulePrefix) {

    /** ProperCase, {@code '_'}, prefixes {@code Symbol} and {@code Rule}: the values in the format's examples. */
    public static IdentifierSettings defaults() {
        return RenderSettings.defaults().identifierSettings();
    }
}
