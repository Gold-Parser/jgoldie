package com.github.rnapoles.jgoldie.pebble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.template.pebble.PebbleTemplateSource;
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

class PgtToPebbleCommandTest {

    private record Outcome(int code, String out, String err) {}

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(List.of(args),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private interface Body {
        void run(Path dir) throws Exception;
    }

    private static void inTempDir(Body body) throws Exception {
        Path dir = Files.createTempDirectory("goldie-pgt2pebble");
        try {
            body.run(dir);
        } finally {
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }

    @Test
    void convertsAFileAndSaysWhereItWentToo() throws Exception {
        inTempDir(dir -> {
            Path out = dir.resolve("Defines.peb");
            Outcome o = run("pgt2pebble", "templates/C_-_Defines.pgt", "-o", out.toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.out().contains("Saving Pebble template to"), o.out());

            String text = Files.readString(out);
            assertTrue(text.startsWith("{# @template-name: C - Defines #}\n") || text.startsWith("{# @template-name:"), text);
            assertTrue(text.contains("{% for symbol in symbols %}"), text);
            assertTrue(text.contains("identifiers('Uppercase', '_', 'PS', 'PS')"), text);
            assertEquals(-1, text.indexOf('\r'));

            PebbleTemplateSource back = PebbleTemplateSource.load(out);
            assertEquals("h", back.info().fileExtension());
        });
    }

    @Test
    void conversionWarningsAreShown() throws Exception {
        inTempDir(dir -> {
            Path pgt = dir.resolve("w.pgt");
            Files.writeString(pgt, "##END-SYMBOL\nhello\n");
            Outcome o = run("pgt2pebble", pgt.toString(), "-o", dir.resolve("w.peb").toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.err().contains("'##END-SYMBOL' is not a known tag"), o.err());
        });
    }

    @Test
    void problemsWithTheTemplateAreReported() throws Exception {
        inTempDir(dir -> {
            Path bad = dir.resolve("bad.pgt");
            Files.writeString(bad, "ok\n##SYMBOLS\nx\n");
            Outcome o = run("pgt2pebble", bad.toString(), "-o", dir.resolve("bad.peb").toString());
            assertEquals(1, o.code());
            assertTrue(o.err().contains("bad.pgt(2): ##SYMBOLS block is never closed"), o.err());
            assertFalse(Files.exists(dir.resolve("bad.peb")));

            Path unsupported = dir.resolve("u.pgt");
            Files.writeString(unsupported, "##DELIMITER '\\'\n##RULES\n%Delimiter%\n##END-RULES\n");
            Outcome u = run("pgt2pebble", unsupported.toString(), "-o", dir.resolve("u.peb").toString());
            assertEquals(1, u.code());
            assertTrue(u.err().contains("backslash"), u.err());
        });
    }

    @Test
    void badUsageIsRejected() {
        assertEquals(0, run("pgt2pebble").code());
        assertEquals(0, run("pgt2pebble", "--help").code());
        assertEquals(1, run("pgt2pebble", "a.pgt", "b.pgt").code());
        assertEquals(1, run("pgt2pebble", "--bogus").code());
        assertEquals(1, run("pgt2pebble", "templates/missing.pgt", "-o", "x.peb").code());
        assertEquals(1, run("pgt2pebble", "templates/C_-_Defines.pgt", "-o").code());
    }
}
