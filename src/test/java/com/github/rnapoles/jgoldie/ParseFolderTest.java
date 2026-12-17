package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.ToolTestSupport.Outcome;
import com.github.rnapoles.jgoldie.tools.ParseCommand;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** {@code jgoldie parse <folder>}: every file is a test case. */
class ParseFolderTest {
    private static Outcome parse(String... args) {
        return ToolTestSupport.run(new ParseCommand(), args);
    }

    @Test
    void reportsPassAndFailPerFileAndTotals() {
        Path dir = ToolTestSupport.folder();
        ToolTestSupport.write(dir, "good.calc", "1 + 2");
        ToolTestSupport.write(dir, "bad.calc", "1 + ");
        Outcome r = parse(dir.toString(), "--lang", "lang/calc.grm");
        assertEquals(1, r.code());
        assertTrue(r.out().contains("PASS " + dir.resolve("good.calc")), r.out());
        assertTrue(r.out().contains("FAIL " + dir.resolve("bad.calc")), r.out());
        assertTrue(r.out().contains("1 passed, 1 failed, 0 skipped"), r.out());
    }

    @Test
    void allPassingFolderExitsZeroAndSavesNothing() throws Exception {
        Path dir = ToolTestSupport.folder();
        ToolTestSupport.write(dir, "one.calc", "1 + 2");
        Outcome r = parse(dir.toString(), "--lang", "lang/calc.grm");
        assertEquals(0, r.code(), r.err());
        try (var files = Files.list(dir)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    void filesWithoutALanguageAreSkipped() {
        Path dir = ToolTestSupport.folder();
        ToolTestSupport.write(dir, "x.unknownext", "1");
        Outcome r = parse(dir.toString(), "--lang-dir", dir.toString());
        assertEquals(0, r.code());
        assertTrue(r.out().contains("SKIP"), r.out());
        assertTrue(r.out().contains("0 passed, 0 failed, 1 skipped"), r.out());
    }

    @Test
    void extOptionLimitsWhichFilesAreChecked() {
        Path dir = ToolTestSupport.folder();
        ToolTestSupport.write(dir, "a.calc", "1");
        ToolTestSupport.write(dir, "b.txt", "not calc at all");
        Outcome r = parse(dir.toString(), "--lang", "lang/calc.grm", "--ext", "calc");
        assertEquals(0, r.code(), r.err());
        assertFalse(r.out().contains("b.txt"), r.out());
    }

    @Test
    void outputFilenamesCannotBeUsedWithAFolder() {
        Outcome r = parse(ToolTestSupport.folder().toString(), "--lang", "lang/calc.grm", "--pto", "x.json");
        assertEquals(1, r.code());
        assertTrue(r.err().contains("cannot be used with a folder"), r.err());
    }
}
