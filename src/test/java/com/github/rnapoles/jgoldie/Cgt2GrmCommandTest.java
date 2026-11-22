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

class Cgt2GrmCommandTest {

    private record Outcome(int code, String out, String err) {}

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(Stream.concat(Stream.of("cgt2grm"), Stream.of(args)).toList(),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static void deleteRecursively(Path dir) throws Exception {
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    @Test
    void printsTheGrammarOnScreen() {
        Outcome o = run("lang/calc.cgt", "-o", "-");
        assertEquals(0, o.code(), o.err());
        assertTrue(o.out().contains("\"Start Symbol\" = <Add Exp>"), o.out());
        assertTrue(o.out().contains("Rebuilt from calc.cgt"), o.out());
        assertFalse(run("lang/calc.cgt", "-o", "-", "--no-comments").out().contains("Rebuilt from"));
    }

    @Test
    void writesAGrammarThatCompilesAndRefusesToOverwriteWithoutForce() throws Exception {
        Path dir = Files.createTempDirectory("goldie-cgt2grm");
        try {
            Path grm = dir.resolve("rebuilt.grm");
            Outcome o = run("lang/Simple.cgt", "-o", grm.toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(Files.exists(grm));

            Outcome again = run("lang/Simple.cgt", "-o", grm.toString());
            assertEquals(2, again.code());
            assertTrue(again.err().contains("--force"), again.err());
            assertEquals(0, run("lang/Simple.cgt", "-o", grm.toString(), "--force").code());

            Path cgt = dir.resolve("again.cgt");
            assertEquals(0, GoldieCli.standard().run(List.of("grmc", grm.toString(), "-o", cgt.toString()),
                    new PrintStream(new ByteArrayOutputStream()), new PrintStream(new ByteArrayOutputStream())));
            assertTrue(Files.size(cgt) > 0);
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void usageErrorsAndBadFilesExitWithTwo() {
        assertEquals(2, run("a.cgt", "b.cgt").code());
        assertEquals(2, run("lang/calc.cgt", "--bogus").code());
        assertEquals(2, run("no-such.cgt", "-o", "-").code());
        assertEquals(2, run("lang/calc.grm", "-o", "-").code());
        Outcome help = run("--help");
        assertEquals(0, help.code());
        assertTrue(help.out().contains("goldie cgt2grm calc.cgt"), help.out());
    }
}
