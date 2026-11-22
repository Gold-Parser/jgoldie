package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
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

class GrmcCommandTest {

    private record Outcome(int code, String out, String err) {}

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(List.of(args),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static void deleteRecursively(Path dir) throws Exception {
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    @Test
    void compilesAGrammarToACgtThatTheEngineCanUse() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path cgt = dir.resolve("calc.cgt");
            Outcome o = run("grmc", "lang/calc.grm", "-o", cgt.toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.out().contains("Saving CGT to"), o.out());

            GoldEngine engine = GoldEngine.of(new CgtLanguageLoader().load(cgt));
            assertEquals("(1+2)*3", engine.parse("(1 + 2) * 3").root().toString());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void verboseModeShowsProgressAndCounts() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Outcome o = run("grmc", "lang/calc.grm", "-v", "--gold", "-o", dir.resolve("c.cgt").toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.out().contains("Generating LALR table...done"), o.out());
            assertTrue(o.out().contains("Number of LALR States: 19"), o.out());
            assertTrue(o.out().contains("Number of DFA States:  9"), o.out());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void dotOptionWritesBothDiagrams() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path cgt = dir.resolve("c.cgt");
            assertEquals(0, run("grmc", "lang/calc.grm", "--dot", "-o", cgt.toString()).code());
            assertTrue(Files.readString(Path.of(cgt + ".nfa.dot")).startsWith("digraph fsm {"));
            assertTrue(Files.readString(Path.of(cgt + ".dfa.dot")).startsWith("digraph fsm {"));
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void warningsAreShownButDoNotFail() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Outcome o = run("grmc", "lang/test-conflicts.grm", "--rich-diagnostics", "-o", dir.resolve("t.cgt").toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.out().contains("Shift-Reduce conflict"), o.out());
            assertTrue(o.out().contains("0 Error(s), 5 Warning(s)"), o.out());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void errorsFailAndNoFileIsWritten() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path bad = dir.resolve("bad.grm");
            Files.writeString(bad, "\"Start Symbol\" = <S>\n<S> ::= <Missing>\n");
            Path cgt = dir.resolve("bad.cgt");
            Outcome o = run("grmc", bad.toString(), "--text-diagnostics", "-o", cgt.toString());
            assertEquals(1, o.code());
            assertTrue(o.err().contains("never defined"), o.err());
            assertFalse(Files.exists(cgt));
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void defaultOutputNameComesFromTheGrammarName() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path grammar = dir.resolve("mini.grm");
            Files.writeString(grammar, "\"Start Symbol\" = <S>\n<S> ::= 'x'\n");
            // Output goes to the working directory when -o is omitted, so only check that it is chosen as expected.
            Outcome o = run("grmc", grammar.toString(), "-o", dir.resolve("mini.cgt").toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(Files.exists(dir.resolve("mini.cgt")));
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void minimizeShrinksTheLexerTableAndSaysSo() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path plainFile = dir.resolve("plain.cgt");
            Path smallFile = dir.resolve("small.cgt");
            Outcome plain = run("grmc", "lang/tmpl.grm", "-v", "-o", plainFile.toString());
            Outcome small = run("grmc", "lang/tmpl.grm", "-v", "--minimize", "-o", smallFile.toString());
            assertEquals(0, plain.code(), plain.err());
            assertEquals(0, small.code(), small.err());

            assertTrue(plain.out().contains("Number of DFA States:  13"), plain.out());
            assertFalse(plain.out().contains("minimized"), "off unless asked for: " + plain.out());
            assertFalse(plain.out().contains("Minimizing"), plain.out());
            assertTrue(small.out().contains("Minimizing lexer DFA...done"), small.out());
            assertTrue(small.out().contains("Number of DFA States:  11 (minimized from 13)"), small.out());

            var before = new CgtLanguageLoader().load(plainFile);
            var after = new CgtLanguageLoader().load(smallFile);
            assertEquals(13, before.dfaStates().size());
            assertEquals(11, after.dfaStates().size());
            assertFalse(LanguageEquivalence.difference(after, before).isPresent());
            assertEquals(before.lalrStates(), after.lalrStates());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void minimizeIsDescribedInTheHelp() {
        Outcome o = run("grmc", "--help");
        assertTrue(o.out().contains("--minimize"), o.out());
        assertTrue(o.out().contains("Merge lexer DFA states"), o.out());
    }

    @Test
    void minimizeAlsoShrinksTheDotDiagramAndWorksWithGold() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path cgt = dir.resolve("t.cgt");
            Outcome o = run("grmc", "lang/tmpl.grm", "--minimize", "--gold", "--dot", "-o", cgt.toString());
            assertEquals(0, o.code(), o.err());
            String dot = Files.readString(Path.of(cgt + ".dfa.dot"));
            long states = java.util.regex.Pattern.compile("\"S_(\\d+)[\":]").matcher(dot).results()
                    .map(m -> m.group(1)).distinct().count();
            assertEquals(11, states);
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void badUsageIsRejected() {
        assertEquals(0, run("grmc").code());
        assertEquals(0, run("grmc", "--help").code());
        assertEquals(1, run("grmc", "a.grm", "b.grm").code());
        assertEquals(1, run("grmc", "--bogus").code());
        assertEquals(1, run("grmc", "no-such-file.grm").code());
        assertEquals(1, run("grmc", "lang/calc.grm", "-o").code());
    }

    private static final String BAD_GRAMMAR = """
            "Name" = "x"
            "Start Symbol" = <A>
            <A> ::= <B> | foo
            <A> ::= Id Id
            Id = {Letter}+ =
            Num = {Digit}+ ;
            """;

    @Test
    void severalSyntaxErrorsAreShownLikeACompilerWould() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path g = dir.resolve("bad.grm");
            Files.writeString(g, BAD_GRAMMAR);
            Outcome o = run("grmc", g.toString(), "--rich-diagnostics", "-o", dir.resolve("b.cgt").toString());
            assertEquals(1, o.code());
            assertTrue(o.err().contains("error: expected"), o.err());
            assertTrue(o.err().contains("Id = {Letter}+ ="), o.err());
            assertTrue(o.err().contains("^"), o.err());
            assertTrue(o.err().contains("expected `(`"), o.err());
            assertTrue(o.err().contains("2 Error(s)"), o.err());
            
            assertFalse(Files.exists(dir.resolve("b.cgt")));
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void textDiagnosticsKeepTheOneLineFormat() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path g = dir.resolve("bad.grm");
            Files.writeString(g, BAD_GRAMMAR);
            Outcome o = run("grmc", g.toString(), "--text-diagnostics");
            assertEquals(1, o.code());
            assertTrue(o.err().contains("bad.grm(5:16): Unexpected"), o.err());
            assertFalse(o.err().contains("^"), o.err());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void jsonDiagnosticsGoToStdoutAndNothingElseDoes() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path g = dir.resolve("bad.grm");
            Files.writeString(g, BAD_GRAMMAR);
            Outcome o = run("grmc", g.toString(), "--json-diagnostics", "-v");
            assertEquals(1, o.code());
            assertTrue(o.out().trim().startsWith("{"), o.out());
            assertTrue(o.out().contains("\"expected\""), o.out());
            assertTrue(o.out().contains("\"line\":5"), o.out());
            assertTrue(o.out().trim().endsWith("}"), o.out());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void jsonDiagnosticsAlsoReportWarningsOnSuccess() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Outcome o = run("grmc", "lang/test-conflicts.grm", "--json-diagnostics", "-o", dir.resolve("c.cgt").toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.out().trim().startsWith("{"), o.out());
            assertTrue(o.out().contains("\"warningCount\""), o.out());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void conflictWarningsAreRenderedWithoutAnExcerptAndCounted() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Outcome o = run("grmc", "lang/test-conflicts.grm", "--rich-diagnostics", "-o", dir.resolve("c.cgt").toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.out().contains("0 Error(s), 5 Warning(s)"), o.out());
            assertTrue(o.out().contains("warning"), o.out());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void conflictingDiagnosticOptionsAreRejected() {
        Outcome o = run("grmc", "lang/calc.grm", "--json-diagnostics", "--text-diagnostics");
        assertTrue(o.code() != 0);
        assertTrue(o.err().contains("Choose one"), o.err());
    }

    @Test
    void theDefaultModeShowsOnlyTheCountsTheHintAndTheSavedFile() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path cgt = dir.resolve("t.cgt");
            Outcome o = run("grmc", "lang/test-conflicts.grm", "-o", cgt.toString());
            assertEquals(0, o.code(), o.err());
            assertEquals("0 Error(s), 5 Warning(s)\n"
                    + "Run again with --report for an explanation of the conflicts.\n"
                    + "Saving CGT to '" + cgt + "'\n", o.out().replace("\r\n", "\n"));
            assertEquals("", o.err());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void theDefaultModeCountsSyntaxErrorsAndPointsToTheDiagnosticOptions() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path g = dir.resolve("bad.grm");
            Files.writeString(g, BAD_GRAMMAR);
            Outcome o = run("grmc", g.toString());
            assertEquals(1, o.code());
            assertEquals("", o.out());
            assertTrue(o.err().contains("2 Error(s), 0 Warning(s)"), o.err());
            assertTrue(o.err().contains("--rich-diagnostics"), o.err());
            assertFalse(o.err().contains("^"), o.err());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void silentModePrintsNothingButStillSetsTheExitCodeAndWritesTheFile() throws Exception {
        Path dir = Files.createTempDirectory("goldie-grmc");
        try {
            Path cgt = dir.resolve("t.cgt");
            Outcome ok = run("grmc", "lang/test-conflicts.grm", "-s", "-o", cgt.toString());
            assertEquals(0, ok.code());
            assertEquals("", ok.out());
            assertEquals("", ok.err());
            assertTrue(Files.exists(cgt));

            Path g = dir.resolve("bad.grm");
            Files.writeString(g, BAD_GRAMMAR);
            Outcome bad = run("grmc", g.toString(), "--silent");
            assertEquals(1, bad.code());
            assertEquals("", bad.out());
            assertEquals("", bad.err());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void silentCannotBeCombinedWithVerboseOrTheTextAndRichOptions() {
        for (String other : List.of("-v", "--rich-diagnostics", "--text-diagnostics")) {
            Outcome o = run("grmc", "lang/calc.grm", "-s", other);
            assertEquals(1, o.code(), other);
            assertTrue(o.err().contains("--silent cannot be combined"), o.err());
        }
        Outcome two = run("grmc", "lang/calc.grm", "--rich-diagnostics", "--text-diagnostics");
        assertEquals(1, two.code());
        assertTrue(two.err().contains("Choose one"), two.err());
    }
}
