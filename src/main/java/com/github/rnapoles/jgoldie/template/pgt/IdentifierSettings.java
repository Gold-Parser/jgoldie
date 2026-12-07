package com.github.rnapoles.jgoldie.template.pgt;

/**
 * Everything that influences how identifiers are generated (usable as a cache key): the capitalisation of each
 * word, the separator between words, the prefix of symbol and of rule identifiers, and whether the terminals
 * of a rule's body take part in the rule's identifier ({@code ##ID-USE-RULE-BODY}).
 */
public record IdentifierSettings(
        IdCase idCase, String separator, String symbolPrefix, String rulePrefix, boolean useRuleBody) {

    /** Settings whose rule identifiers include the rule's body terminals, which is GOLD's default. */
    public IdentifierSettings(IdCase idCase, String separator, String symbolPrefix, String rulePrefix) {
        this(idCase, separator, symbolPrefix, rulePrefix, true);
    }

    /** ProperCase, {@code '_'}, prefixes {@code Symbol} and {@code Rule}: the values in the format's examples. */
    public static IdentifierSettings defaults() {
        return RenderSettings.defaults().identifierSettings();
    }
}
