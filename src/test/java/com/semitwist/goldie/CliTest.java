package com.semitwist.goldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.semitwist.goldie.tools.GoldieCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class CliTest {

    private record Outcome(int code, String out, String err) {}

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(List.of(args),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static Path tempDir() throws Exception {
        return Files.createTempDirectory("goldie-cli");
    }

    private static void deleteRecursively(Path dir) throws Exception {
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    @Test
    void noArgumentsPrintsUsageAndFails() {
        Outcome o = run();
        assertEquals(1, o.code());
        assertTrue(o.out().contains("Usage: goldie <command>"));
        assertTrue(o.out().contains("dumpcgt"));
    }

    @Test
    void unknownCommandFails() {
        Outcome o = run("frobnicate");
        assertEquals(1, o.code());
        assertTrue(o.err().contains("Unknown command: frobnicate"));
    }

    @Test
    void versionFlag() {
        assertEquals("Goldie " + GoldieInfo.VERSION, run("--version").out().trim());
    }

    @Test
    void parseSavesTokensAndTree() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("s.calc");
            Files.writeString(source, "(1 + 2) * 3");
            Outcome o = run("parse", source.toString(), "--lang", "lang/calc.cgt");
            assertEquals(0, o.code(), o.err());
            String tree = Files.readString(Path.of(source + ".pt.json"));
            assertTrue(tree.contains("\"name\":\"0: <Add Exp>\""), tree);
            assertTrue(tree.contains("\"parseTreeMode\":\"true\""));
            assertTrue(Files.readString(Path.of(source + ".tk.json")).contains("\"name\":\"0: Tokens\""));
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void parseInfersTheLanguageFromTheExtension() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("s.calc");
            Files.writeString(source, "1+1");
            Outcome o = run("parse", source.toString(), "--lang-dir", "lang", "--no-tk", "-t", "xml", "-p");
            assertEquals(0, o.code(), o.err());
            assertTrue(Files.readString(Path.of(source + ".pt.xml")).contains("<node name=\"0: &lt;Add Exp&gt;\""));
            assertFalse(Files.exists(Path.of(source + ".tk.xml")));
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void parseReportsSyntaxErrorsAndStillSavesTokens() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("bad.calc");
            Files.writeString(source, "10 + / 20");
            Outcome o = run("parse", source.toString(), "--lang", "lang/calc.cgt", "--no-pt");
            assertEquals(1, o.code());
            assertTrue(o.err().contains("(1:6): Unexpected /: '/'"), o.err());
            assertTrue(Files.exists(Path.of(source + ".tk.json")));
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void parseReportsLexErrors() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("bad.calc");
            Files.writeString(source, "1 + abc");
            Outcome o = run("parse", source.toString(), "--lang", "lang/calc.cgt");
            assertEquals(1, o.code());
            assertTrue(o.err().contains("Syntax Error: 'abc'"), o.err());
            assertTrue(o.err().contains("1 Error(s)"), o.err());
            assertFalse(Files.exists(Path.of(source + ".pt.json")));
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void parseRejectsBadUsage() {
        assertEquals(1, run("parse", "a", "b").code());
        assertEquals(1, run("parse", "--bogus").code());
        assertEquals(1, run("parse", "x.calc", "-t", "yaml").code());
        assertEquals(1, run("parse", "x.calc", "--lang").code());
        assertEquals(1, run("parse", "--no-pt").code());
        assertEquals(0, run("parse", "--help").code());
        assertEquals(0, run("parse", "/?").code());
    }

    @Test
    void parseWithMissingLanguageFails() {
        Outcome o = run("parse", "lang/valid_sample1.calc", "--lang", "lang/nope.cgt");
        assertEquals(1, o.code());
        assertTrue(o.err().contains("Not found"), o.err());
    }

    @Test
    void dumpcgtWritesTheDump() throws Exception {
        Path dir = tempDir();
        try {
            Path out = dir.resolve("calc.txt");
            Outcome o = run("dumpcgt", "src/test/resources/original-dumpcgt/calc.cgt", "-o", out.toString(), "--no-filename");
            assertEquals(0, o.code(), o.err());
            String expected = new String(Files.readAllBytes(Path.of("src/test/resources/original-dumpcgt/calc.cgt.txt")), StandardCharsets.UTF_8)
                    .replace("\r\n", "\n");
            expected = expected.substring(expected.indexOf('\n') + 1); // drop the "File : ..." line
            String actual = Files.readString(out).replace(System.lineSeparator(), "\n");
            assertEquals(expected, actual);
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void dumpcgtRejectsBadUsage() {
        assertEquals(1, run("dumpcgt", "a.cgt", "b.cgt").code());
        assertEquals(1, run("dumpcgt", "--nope").code());
        assertEquals(1, run("dumpcgt", "lang/missing.cgt", "-o", "x").code());
        assertEquals(0, run("dumpcgt").code());
    }

    @Test
    void genericParseSampleDescribesLanguageAndTree() {
        Outcome o = run("generic-parse", "lang/valid_sample2.calc", "lang/calc.cgt");
        assertEquals(0, o.code(), o.err());
        assertTrue(o.out().contains("Name:    Calc"));
        assertTrue(o.out().contains("Root of parse tree has 3 child node(s):"));
        assertEquals(1, run("generic-parse", "lang/invalid_sample2.calc", "lang/calc.cgt").code());
        assertEquals(1, run("generic-parse").code());
    }
}
