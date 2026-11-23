package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class HighlightColorsFileTest {

    @Test
    void loadsAFileAsUtf8() throws IOException {
        Path file = Files.createTempFile("colors", ".properties");
        try {
            Files.writeString(file, "# colores áé\nset = #0A0B0C\n", StandardCharsets.UTF_8);
            assertEquals("#0A0B0C", HighlightColors.load(file).look(HighlightCategory.SET).color());
        } finally {
            Files.delete(file);
        }
    }

    @Test
    void aMissingFileIsAnIoException() {
        assertThrows(IOException.class, () -> HighlightColors.load(Path.of("no-such-colors.properties")));
    }

    @Test
    void theSamplePropertyFileLoadsWithoutWarnings() throws IOException {
        HighlightColors sample = HighlightColors.load(Path.of("docs/goldie-lsp-colors.properties"));
        assertTrue(sample.warnings().isEmpty(), sample.warnings().toString());
    }

    @Test
    void theSampleListsTheDefaultOfEveryCategory() throws IOException {
        HighlightColors sample = HighlightColors.load(Path.of("docs/goldie-lsp-colors.properties"));
        for (HighlightCategory c : HighlightCategory.values()) {
            assertEquals(HighlightColors.defaults().look(c), sample.look(c), c.key());
        }
    }
}
