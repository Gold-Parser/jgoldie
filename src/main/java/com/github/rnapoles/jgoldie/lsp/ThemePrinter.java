package com.github.rnapoles.jgoldie.lsp;

import java.util.List;
import java.util.Locale;

/**
 * Writes the colours as settings for an editor. LSP lets a server say what kind of text something is, but not what
 * colour it has: the colour comes from the editor's theme. This turns a {@link HighlightColors} into the theme rules
 * that colour the server's token types accordingly.
 */
public final class ThemePrinter {
    private ThemePrinter() {}

    /** The editors {@link #print} knows. */
    public static final List<String> EDITORS = List.of("vscode", "neovim");

    /** @param languageId the VS Code language id or the Neovim filetype of {@code .grm} files */
    public static String print(String editor, HighlightColors colors, String languageId) {
        return switch (editor.toLowerCase(Locale.ROOT)) {
            case "vscode" -> vscode(colors, languageId);
            case "neovim" -> neovim(colors, languageId);
            default -> throw new IllegalArgumentException("Unknown editor '" + editor + "' (use " + String.join(", ", EDITORS) + ")");
        };
    }

    /** A VS Code {@code settings.json} fragment: semantic token colour rules for one language. */
    static String vscode(HighlightColors colors, String languageId) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"[").append(languageId).append("]\": {\n")
                .append("    \"editor.semanticHighlighting.enabled\": true,\n")
                .append("    \"editor.semanticTokenColorCustomizations\": {\n")
                .append("      \"enabled\": true,\n      \"rules\": {\n");
        HighlightCategory[] all = HighlightCategory.values();
        for (int i = 0; i < all.length; i++) {
            HighlightCategory c = all[i];
            HighlightColors.Look look = colors.look(c);
            String selector = c.tokenType() + (c.modifier() != null ? ":" + c.modifier() : "");
            sb.append("        \"").append(selector).append("\": { \"foreground\": \"").append(look.color()).append('"');
            for (String style : look.styles()) {
                sb.append(", \"").append(style).append("\": true");
            }
            sb.append(" }").append(i < all.length - 1 ? "," : "").append('\n');
        }
        return sb.append("      }\n    }\n  }\n}\n").toString();
    }

    /** Lua for Neovim's {@code init.lua}: highlight groups of the LSP token types, for one filetype. */
    static String neovim(HighlightColors colors, String languageId) {
        StringBuilder sb = new StringBuilder("-- Goldie grammar highlighting (semantic tokens of the language server)\n");
        for (HighlightCategory c : HighlightCategory.values()) {
            HighlightColors.Look look = colors.look(c);
            String group = c.modifier() == null
                    ? "@lsp.type." + c.tokenType() + "." + languageId
                    : "@lsp.typemod." + c.tokenType() + "." + c.modifier() + "." + languageId;
            sb.append("vim.api.nvim_set_hl(0, \"").append(group).append("\", { fg = \"")
                    .append(look.color(), 0, 7).append('"');
            for (String style : look.styles()) {
                sb.append(", ").append(style).append(" = true");
            }
            sb.append(" })\n");
        }
        return sb.toString();
    }
}
