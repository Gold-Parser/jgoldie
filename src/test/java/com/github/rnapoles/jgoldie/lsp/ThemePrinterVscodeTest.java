package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ThemePrinterVscodeTest {

    private final String out = ThemePrinter.print("vscode", HighlightColors.defaults(), "grm");

    @Test
    void isValidJsonForTheGivenLanguage() {
        Object rules = Json.get(Json.parse(out), "[grm]", "editor.semanticTokenColorCustomizations", "rules");
        assertTrue(rules instanceof java.util.Map<?, ?>);
    }

    @Test
    void ruleCarriesTheColorOfTheCategory() {
        assertEquals(HighlightCategory.NONTERMINAL.defaultColor(),
                Json.string(Json.parse(out), "[grm]", "editor.semanticTokenColorCustomizations", "rules", "type", "foreground"));
    }

    @Test
    void builtInSetsUseTheDefaultLibraryModifierSelector() {
        assertEquals(HighlightCategory.BUILTIN_SET.defaultColor(),
                Json.string(Json.parse(out), "[grm]", "editor.semanticTokenColorCustomizations", "rules",
                        "enum:defaultLibrary", "foreground"));
    }

    @Test
    void stylesBecomeBooleanFlags() {
        assertEquals(true, Json.get(Json.parse(out), "[grm]", "editor.semanticTokenColorCustomizations", "rules",
                "comment", "italic"));
    }

    @Test
    void usesTheLanguageIdGiven() {
        assertTrue(ThemePrinter.print("vscode", HighlightColors.defaults(), "gold").contains("\"[gold]\""));
    }
}
