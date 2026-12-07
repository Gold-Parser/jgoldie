package com.github.rnapoles.jgoldie.template.pgt;

import java.util.Locale;
import java.util.Optional;

/**
 * The tags that change how the following output is produced.
 *
 * <p>This list, and which of these are recognised as settings at all (as opposed to table-structure tags),
 * is taken from GOLD Parser Builder's own {@code IsGlobalName} (read from the project's decompiled
 * reference, {@code ProgramTemplate.cs}): {@code ID-CASE}, {@code ID-SEPARATOR}, {@code ID-SYMBOL-PREFIX},
 * {@code ID-RULE-PREFIX}, {@code DELIMITER} and {@code RANGE-CHARS} were already here and are confirmed
 * correct; {@link #ID_USE_RULE_BODY}, {@link #TRUE_VALUE}, {@link #FALSE_VALUE} and {@link #UNSET_VALUE}
 * are recognised by the Builder but were missing from this list, so a template setting one of them used to
 * be rejected as an unknown tag. They are accepted and stored faithfully now (see {@link RenderSettings}).
 * {@code ID-USE-RULE-BODY} controls {@link IdentifierGenerator}. The reference implementation itself never
 * substitutes {@code TRUE-VALUE} / {@code FALSE-VALUE} / {@code UNSET-VALUE} (they serve GOLD 5's group
 * table, which this project's {@code Language} does not represent); here they customise
 * {@code %CaseSensitive%} and unset {@code ##PARAMETERS} values instead.
 */
public enum SettingType {
    ID_CASE("ID-CASE"),
    ID_SEPARATOR("ID-SEPARATOR"),
    ID_SYMBOL_PREFIX("ID-SYMBOL-PREFIX"),
    ID_RULE_PREFIX("ID-RULE-PREFIX"),
    /** {@code "False"} (case-insensitive) excludes a rule's body symbols from its generated identifier; anything else, including unset, includes them. */
    ID_USE_RULE_BODY("ID-USE-RULE-BODY"),
    DELIMITER("DELIMITER"),
    RANGE_CHARS("RANGE-CHARS"),
    TRUE_VALUE("TRUE-VALUE"),
    FALSE_VALUE("FALSE-VALUE"),
    UNSET_VALUE("UNSET-VALUE");

    private final String tagName;

    SettingType(String tagName) {
        this.tagName = tagName;
    }

    /** The tag without the leading {@code ##}. */
    public String tagName() {
        return tagName;
    }

    static Optional<SettingType> forTag(String upperCaseName) {
        for (SettingType type : values()) {
            if (type.tagName.equals(upperCaseName)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }

    static String normalise(String name) {
        return name.toUpperCase(Locale.ROOT);
    }
}
