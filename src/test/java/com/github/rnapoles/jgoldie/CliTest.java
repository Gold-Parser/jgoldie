package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.tools.GoldieCli;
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
        assertTrue(o.out().contains("Usage: jgoldie <command>"));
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
    void parseReportsEveryErrorOfTheFile() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("bad.calc");
            Files.writeString(source, "1 + * 3 + 4 ) 5");
            Outcome o = run("parse", source.toString(), "--lang", "lang/calc.cgt", "--no-tk");
            assertEquals(1, o.code());
            assertTrue(o.err().contains("(1:5): Unexpected *: '*'. Expected: '(', '-', Number"), o.err());
            assertTrue(o.err().contains("(1:13): Unexpected ): ')'"), o.err());
            assertTrue(o.err().contains("2 Error(s)"), o.err());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void jsonDiagnosticsGoToStandardOutputAlone() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("bad.calc");
            Files.writeString(source, "10 + / 20");
            Outcome o = run("parse", source.toString(), "--lang", "lang/calc.cgt", "--json-diagnostics", "--debug");
            assertEquals(1, o.code());
            assertTrue(o.out().startsWith("{\"diagnostics\":[{\"severity\":\"error\""), o.out());
            assertTrue(o.out().endsWith("\"errorCount\":1,\"warningCount\":0}\n"), o.out());
            assertFalse(o.out().contains("Saving"), o.out());
            assertEquals("", o.err());
            assertTrue(Files.exists(Path.of(source + ".tk.json")), "the token file is still written");
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void jsonDiagnosticsForAValidFileAreEmpty() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("ok.calc");
            Files.writeString(source, "1 + 2");
            Outcome o = run("parse", source.toString(), "--lang", "lang/calc.cgt", "--json-diagnostics", "--no-tk");
            assertEquals(0, o.code());
            assertEquals("{\"diagnostics\":[],\"errorCount\":0,\"warningCount\":0}\n", o.out());
            assertTrue(Files.exists(Path.of(source + ".pt.json")));
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void richDiagnosticsShowTheSourceLine() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("bad.calc");
            Files.writeString(source, "10 + / 20");
            Outcome o = run("parse", source.toString(), "--lang", "lang/calc.cgt", "--rich-diagnostics", "--no-tk");
            assertEquals(1, o.code());
            assertTrue(o.err().contains("1 | 10 + / 20\n  |      ^ unexpected token\n"), o.err());
            assertTrue(o.err().contains("= help: remove `/`"), o.err());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void theNumberOfExpectedTokensAndOfErrorsCanBeLimited() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("bad.calc");
            Files.writeString(source, "1 2 + 3 + * 4");
            Outcome o = run("parse", source.toString(), "--lang", "lang/calc.cgt", "--no-tk",
                    "--max-expected", "2", "--max-errors", "1");
            assertTrue(o.err().contains("Expected: ')', '*', ... (4 more)"), o.err());
            assertTrue(o.err().contains("2 Error(s)"), "the count is of all errors found: " + o.err());
            assertFalse(o.err().contains("Unexpected *"), "only the first error is listed: " + o.err());
            assertEquals(1, run("parse", source.toString(), "--max-errors", "0").code());
            assertEquals(1, run("parse", source.toString(), "--max-expected", "x").code());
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

    @Test
    void aGrammarCanBeUsedAsTheLanguageDirectly() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("s.calc");
            Files.writeString(source, "1 + 2");
            Outcome o = run("parse", source.toString(), "--lang", "lang/calc.grm", "--no-tk", "--no-pt");
            assertEquals(0, o.code(), o.err());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void problemsInAGrammarUsedAsTheLanguageAreReported() throws Exception {
        Path dir = tempDir();
        try {
            Path source = dir.resolve("s.calc");
            Files.writeString(source, "1 + 2");
            Path grammar = dir.resolve("bad.grm");
            Files.writeString(grammar, "\"Name\" = \"x\"\n\"Start Symbol\" = <A>\n<A> ::= a\nId = {Letter}+ =\n");
            Outcome o = run("parse", source.toString(), "--lang", grammar.toString(), "--rich-diagnostics");
            assertEquals(1, o.code());
            assertTrue(o.err().contains("Id = {Letter}+ ="), o.err());
            assertTrue(o.err().contains("^"), o.err());
            Outcome j = run("parse", source.toString(), "--lang", grammar.toString(), "--json-diagnostics");
            assertEquals(1, j.code());
            assertTrue(j.out().contains("\"expected\""), j.out());
        } finally {
            deleteRecursively(dir);
        }
    }
}
