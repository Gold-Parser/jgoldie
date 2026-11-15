package com.semitwist.goldie.template;

/**
 * The settings a template can change while it is being expanded. The defaults are the values used in
 * the format's documentation examples (ProperCase, {@code '_'}, prefixes {@code Symbol} and {@code Rule}).
 */
public record RenderSettings(
        IdCase idCase, String idSeparator, String symbolPrefix, String rulePrefix, String delimiter, String rangeChars) {

    public static RenderSettings defaults() {
        return new RenderSettings(IdCase.PROPER, "_", "Symbol", "Rule", "", "..");
    }

    /** These settings changed as the given tag says. */
    public RenderSettings with(TemplateNode.Setting setting) {
        String value = setting.value();
        return switch (setting.type()) {
            case ID_CASE -> new RenderSettings(IdCase.parse(value), idSeparator, symbolPrefix, rulePrefix, delimiter, rangeChars);
            case ID_SEPARATOR -> new RenderSettings(idCase, value, symbolPrefix, rulePrefix, delimiter, rangeChars);
            case ID_SYMBOL_PREFIX -> new RenderSettings(idCase, idSeparator, value, rulePrefix, delimiter, rangeChars);
            case ID_RULE_PREFIX -> new RenderSettings(idCase, idSeparator, symbolPrefix, value, delimiter, rangeChars);
            case DELIMITER -> new RenderSettings(idCase, idSeparator, symbolPrefix, rulePrefix, value, rangeChars);
            case RANGE_CHARS -> new RenderSettings(idCase, idSeparator, symbolPrefix, rulePrefix, delimiter, value);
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
        return new IdentifierSettings(idCase, idSeparator, symbolPrefix, rulePrefix);
    }
}
