package com.github.rnapoles.jgoldie.template.pgt;

/**
 * The settings a template can change while it is being expanded. The defaults for the first six are the
 * values used in the format's documentation examples (ProperCase, {@code '_'}, prefixes {@code Symbol} and
 * {@code Rule}). The last four ({@code useRuleBodyForIds}, {@code trueValue}, {@code falseValue},
 * {@code unsetValue}) correspond to settings GOLD Parser Builder itself recognises (confirmed from the
 * project's decompiled reference, {@code ProgramTemplate.cs}) that this project did not previously accept at
 * all; they are now parsed and carried faithfully, with the same defaults the reference implementation uses
 * (an unset {@code ID-USE-RULE-BODY} means {@code true}; the other three default to the empty string).
 * {@code useRuleBodyForIds} reaches {@link IdentifierGenerator} through {@link #identifierSettings()};
 * {@code trueValue}/{@code falseValue} replace {@code True}/{@code False} in {@code %CaseSensitive%}, and
 * {@code unsetValue} replaces a blank grammar property in {@code ##PARAMETERS} (the reference implementation
 * itself never substitutes them — see {@link SettingType}).
 */
public record RenderSettings(
        IdCase idCase, String idSeparator, String symbolPrefix, String rulePrefix, String delimiter,
        String rangeChars, boolean useRuleBodyForIds, String trueValue, String falseValue, String unsetValue) {

    public static RenderSettings defaults() {
        return new RenderSettings(IdCase.PROPER, "_", "Symbol", "Rule", "", "..", true, "", "", "");
    }

    /** These settings changed as the given tag says. */
    public RenderSettings with(TemplateNode.Setting setting) {
        String value = setting.value();
        return switch (setting.type()) {
            case ID_CASE -> new RenderSettings(IdCase.parse(value), idSeparator, symbolPrefix, rulePrefix, delimiter,
                    rangeChars, useRuleBodyForIds, trueValue, falseValue, unsetValue);
            case ID_SEPARATOR -> new RenderSettings(idCase, value, symbolPrefix, rulePrefix, delimiter,
                    rangeChars, useRuleBodyForIds, trueValue, falseValue, unsetValue);
            case ID_SYMBOL_PREFIX -> new RenderSettings(idCase, idSeparator, value, rulePrefix, delimiter,
                    rangeChars, useRuleBodyForIds, trueValue, falseValue, unsetValue);
            case ID_RULE_PREFIX -> new RenderSettings(idCase, idSeparator, symbolPrefix, value, delimiter,
                    rangeChars, useRuleBodyForIds, trueValue, falseValue, unsetValue);
            // GOLD's own rule: false only if the value case-insensitively equals "FALSE"; anything else
            // (including unset, or any other text) means true.
            case ID_USE_RULE_BODY -> new RenderSettings(idCase, idSeparator, symbolPrefix, rulePrefix, delimiter,
                    rangeChars, !value.strip().equalsIgnoreCase("FALSE"), trueValue, falseValue, unsetValue);
            case DELIMITER -> new RenderSettings(idCase, idSeparator, symbolPrefix, rulePrefix, value,
                    rangeChars, useRuleBodyForIds, trueValue, falseValue, unsetValue);
            case RANGE_CHARS -> new RenderSettings(idCase, idSeparator, symbolPrefix, rulePrefix, delimiter,
                    value, useRuleBodyForIds, trueValue, falseValue, unsetValue);
            case TRUE_VALUE -> new RenderSettings(idCase, idSeparator, symbolPrefix, rulePrefix, delimiter,
                    rangeChars, useRuleBodyForIds, value, falseValue, unsetValue);
            case FALSE_VALUE -> new RenderSettings(idCase, idSeparator, symbolPrefix, rulePrefix, delimiter,
                    rangeChars, useRuleBodyForIds, trueValue, value, unsetValue);
            case UNSET_VALUE -> new RenderSettings(idCase, idSeparator, symbolPrefix, rulePrefix, delimiter,
                    rangeChars, useRuleBodyForIds, trueValue, falseValue, value);
        };
    }

    /** These settings changed by each of the tags in turn. */
    public RenderSettings withAll(Iterable<TemplateNode.Setting> settings) {
        RenderSettings result = this;
        for (TemplateNode.Setting setting : settings) {
            result = result.with(setting);
        }
        return result;
    }

    /** The part of the settings that determines the generated identifiers. */
    public IdentifierSettings identifierSettings() {
        return new IdentifierSettings(idCase, idSeparator, symbolPrefix, rulePrefix, useRuleBodyForIds);
    }
}
