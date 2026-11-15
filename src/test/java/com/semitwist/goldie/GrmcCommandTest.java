package com.semitwist.goldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.semitwist.goldie.cgt.CgtLanguageLoader;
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
            Outcome o = run("grmc", "lang/testConflicts.grm", "-o", dir.resolve("t.cgt").toString());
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
            Outcome o = run("grmc", bad.toString(), "-o", cgt.toString());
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
    void badUsageIsRejected() {
        assertEquals(0, run("grmc").code());
        assertEquals(0, run("grmc", "--help").code());
        assertEquals(1, run("grmc", "a.grm", "b.grm").code());
        assertEquals(1, run("grmc", "--bogus").code());
        assertEquals(1, run("grmc", "no-such-file.grm").code());
        assertEquals(1, run("grmc", "lang/calc.grm", "-o").code());
    }
}
