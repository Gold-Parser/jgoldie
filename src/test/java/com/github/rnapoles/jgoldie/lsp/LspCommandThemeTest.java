package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.tools.GoldieCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class LspCommandThemeTest {

    private record Outcome(int code, String out, String err) {}

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        List<String> all = new ArrayList<>(List.of("lsp"));
        all.addAll(List.of(args));
        int code = GoldieCli.standard().run(all, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    @Test
    void printThemePrintsSettingsAndDoesNotStartTheServer() {
        Outcome r = run("--print-theme", "vscode");
        assertEquals(0, r.code());
        assertTrue(r.out().contains("editor.semanticTokenColorCustomizations"), r.out());
    }

    @Test
    void colorsFileColorsAppearInThePrintedTheme() {
        Outcome r = run("--colors", "docs/goldie-lsp-colors.properties", "--print-theme", "neovim");
        assertEquals(0, r.code());
        assertTrue(r.out().contains("#1565C0"), r.out());
    }

    @Test
    void languageIdIsUsedInThePrintedTheme() {
        assertTrue(run("--print-theme", "neovim", "--language-id", "gold").out().contains("@lsp.type.type.gold"));
    }

    @Test
    void missingColorsFileIsAnError() {
        Outcome r = run("--colors", "no-such.properties", "--print-theme", "vscode");
        assertEquals(1, r.code());
        assertTrue(r.err().contains("Cannot read the colours file"), r.err());
    }

    @Test
    void warningsOfTheColorsFileGoToStandardError() throws Exception {
        java.nio.file.Path f = java.nio.file.Files.createTempFile("c", ".properties");
        try {
            java.nio.file.Files.writeString(f, "set = blue\n");
            Outcome r = run("--colors", f.toString(), "--print-theme", "vscode");
            assertEquals(0, r.code());
            assertTrue(r.err().contains("Bad colour 'blue'"), r.err());
        } finally {
            java.nio.file.Files.delete(f);
        }
    }

    @Test
    void unknownEditorIsAUsageError() {
        Outcome r = run("--print-theme", "emacs");
        assertEquals(1, r.code());
        assertTrue(r.err().contains("Unknown editor"), r.err());
    }
}
