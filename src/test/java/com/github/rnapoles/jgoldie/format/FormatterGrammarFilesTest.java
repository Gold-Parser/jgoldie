package com.github.rnapoles.jgoldie.format;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The grammars shipped in {@code lang/}: formatting is stable and passes the formatter's own safety check. */
class FormatterGrammarFilesTest {

    private static List<Path> grammars() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("lang"))) {
            return files.filter(p -> p.toString().endsWith(".grm")).toList();
        }
    }

    @Test
    void thereAreGrammarsToCheck() throws IOException {
        assertTrue(grammars().size() >= 10);
    }

    @Test
    void formattingTwiceGivesTheSameText() throws IOException {
        GrammarFormatter formatter = new GrammarFormatter();
        for (Path file : grammars()) {
            String once = formatter.format(Files.readString(file));
            assertEquals(once, formatter.format(once), file.toString());
        }
    }

    @Test
    void formattingNeverChangesAnythingButWhiteSpace() throws IOException {
        GrammarFormatter formatter = new GrammarFormatter();
        for (Path file : grammars()) {
            String text = Files.readString(file);
            // format() throws FormatException itself if the tokens or the other text differ
            String out = formatter.format(text);
            assertEquals(text.replaceAll("\\s", ""), out.replaceAll("\\s", ""), file.toString());
        }
    }
}
