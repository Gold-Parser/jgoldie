package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.tools.GoldieCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GrmcDotTest {

    private static int run(PrintStream err, String... args) {
        PrintStream out = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
        return GoldieCli.standard().run(List.of(args), out, err);
    }

    @Test
    void dotWritesLexerAndLalrGraphs(@TempDir Path dir) throws Exception {
        Path cgt = dir.resolve("calc.cgt");
        int code = run(System.err, "grmc", "lang/calc.grm", "-o", cgt.toString(), "--dot");
        assertEquals(0, code);
        assertTrue(Files.readString(Path.of(cgt + ".dfa.dot")).contains("__start -> \"S_0\""));
        assertTrue(Files.exists(Path.of(cgt + ".nfa.dot")));
        String lalr = Files.readString(Path.of(cgt + ".lalr.dot"));
        assertTrue(lalr.startsWith("digraph lalr {"));
        assertTrue(lalr.contains("R_8 [ shape=box"), "reduced rules are boxes");
        assertTrue(lalr.contains("ACCEPT"));
        assertTrue(lalr.contains("style=dashed"), "goto edges are dashed");
        assertTrue(!Files.exists(Path.of(cgt + ".tree.dot")));
    }

    @Test
    void dotTreeWritesParseTree(@TempDir Path dir) throws Exception {
        Path cgt = dir.resolve("calc.cgt");
        int code = run(System.err, "grmc", "lang/calc.grm", "-o", cgt.toString(), "--dot-tree", "lang/valid_sample1.calc");
        assertEquals(0, code);
        String tree = Files.readString(Path.of(cgt + ".tree.dot"));
        assertTrue(tree.startsWith("digraph parsetree {"));
        assertTrue(tree.contains("<Add Exp>") && tree.contains("Number"));
        assertTrue(!Files.exists(Path.of(cgt + ".lalr.dot")));
    }

    @Test
    void dotTreeWithBadSampleFailsButKeepsCgt(@TempDir Path dir) throws Exception {
        Path cgt = dir.resolve("calc.cgt");
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = run(new PrintStream(err, true, StandardCharsets.UTF_8),
                "grmc", "lang/calc.grm", "-o", cgt.toString(), "--dot-tree", "lang/invalid_sample1.calc");
        assertEquals(1, code);
        assertTrue(Files.exists(cgt));
        assertTrue(!Files.exists(Path.of(cgt + ".tree.dot")));
    }
}
