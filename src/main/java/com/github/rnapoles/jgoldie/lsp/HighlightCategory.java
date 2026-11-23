package com.github.rnapoles.jgoldie.lsp;

import java.util.Locale;
import java.util.Optional;

/**
 * The kinds of text in a grammar that get their own colour. Each maps to one LSP semantic token type (and for built-in
 * sets also a modifier), so that an editor can colour it from its theme. The {@link #key() key} is the name used in the
 * colour property file.
 */
public enum HighlightCategory {
    PARAMETER("parameter", "property", null, "#8E24AA", "bold"),
    NONTERMINAL("nonterminal", "type", null, "#1565C0", ""),
    SET("set", "enum", null, "#2E7D32", ""),
    BUILTIN_SET("builtinSet", "enum", "defaultLibrary", "#00897B", ""),
    TERMINAL("terminal", "variable", null, "#AD1457", ""),
    LITERAL("literal", "string", null, "#E65100", ""),
    SET_LITERAL("setLiteral", "regexp", null, "#6A1B9A", ""),
    OPERATOR("operator", "operator", null, "#546E7A", ""),
    COMMENT("comment", "comment", null, "#78909C", "italic");

    private final String key;
    private final String tokenType;
    private final String modifier;
    private final String defaultColor;
    private final String defaultStyle;

    HighlightCategory(String key, String tokenType, String modifier, String defaultColor, String defaultStyle) {
        this.key = key;
        this.tokenType = tokenType;
        this.modifier = modifier;
        this.defaultColor = defaultColor;
        this.defaultStyle = defaultStyle;
    }

    /** The name in the property file, for example {@code nonterminal}. */
    public String key() {
        return key;
    }

    /** The LSP semantic token type this category is sent as, for example {@code type}. */
    public String tokenType() {
        return tokenType;
    }

    /** The extra LSP token modifier this category is sent with, or null. */
    public String modifier() {
        return modifier;
    }

    public String defaultColor() {
        return defaultColor;
    }

    /** Space separated styles ({@code bold italic underline}) of the default look; may be empty. */
    public String defaultStyle() {
        return defaultStyle;
    }

    /** Looks a category up by its property-file name, ignoring case. */
    public static Optional<HighlightCategory> byKey(String key) {
        for (HighlightCategory c : values()) {
            if (c.key.equalsIgnoreCase(key.strip().toLowerCase(Locale.ROOT))) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }
}
