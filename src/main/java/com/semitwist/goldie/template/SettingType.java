package com.semitwist.goldie.template;

import java.util.Locale;
import java.util.Optional;

/** The tags that change how the following output is produced. */
public enum SettingType {
    ID_CASE("ID-CASE"),
    ID_SEPARATOR("ID-SEPARATOR"),
    ID_SYMBOL_PREFIX("ID-SYMBOL-PREFIX"),
    ID_RULE_PREFIX("ID-RULE-PREFIX"),
    DELIMITER("DELIMITER"),
    RANGE_CHARS("RANGE-CHARS");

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
