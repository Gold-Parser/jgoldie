package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ThemePrinterNeovimTest {

    private final String out = ThemePrinter.print("neovim", HighlightColors.defaults(), "gold");

    @Test
    void setsTheHighlightGroupOfATokenTypeForTheFiletype() {
        assertTrue(out.contains("vim.api.nvim_set_hl(0, \"@lsp.type.type.gold\", { fg = \"#1565C0\" })"), out);
    }

    @Test
    void builtInSetsUseTheTypeModifierGroup() {
        assertTrue(out.contains("@lsp.typemod.enum.defaultLibrary.gold"), out);
    }

    @Test
    void stylesBecomeLuaFlags() {
        assertTrue(out.contains("\"@lsp.type.comment.gold\", { fg = \"#78909C\", italic = true })"), out);
    }

    @Test
    void dropsTheAlphaChannelBecauseNeovimHasNone() throws Exception {
        HighlightColors c = HighlightColors.parse(new java.io.StringReader("set = #11223344"));
        assertTrue(ThemePrinter.print("neovim", c, "gold").contains("fg = \"#112233\""));
    }

    @Test
    void unknownEditorIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> ThemePrinter.print("emacs", HighlightColors.defaults(), "grm"));
    }
}
