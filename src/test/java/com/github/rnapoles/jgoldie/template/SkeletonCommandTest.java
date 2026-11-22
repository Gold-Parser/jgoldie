package com.github.rnapoles.jgoldie.template;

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

class SkeletonCommandTest {

    private record Outcome(int code, String out, String err) {}

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(List.of(args),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static void inTempDir(ThrowingConsumer test) throws Exception {
        Path dir = Files.createTempDirectory("goldie-skeleton");
        try {
            test.accept(dir);
        } finally {
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }

    private interface ThrowingConsumer {
        void accept(Path dir) throws Exception;
    }

    @Test
    void infoDescribesATemplateWithoutGeneratingAnything() {
        Outcome o = run("skeleton", "--info", "templates/C-Sharp_-_Calitha.pgt");
        assertEquals(0, o.code(), o.err());
        // println ends lines with the platform's separator (CRLF on Windows), so compare with LF.
        String out = o.out().replace("\r\n", "\n");
        assertTrue(out.contains("Template       : C# - Calitha Engine"), out);
        assertTrue(out.contains("File extension : cs"), out);
        assertTrue(out.contains("ID case        : UPPER"), out);
        assertTrue(out.contains("Notes:\n  This template creates the constants"), out);
    }

    @Test
    void infoShowsTheSystemVersion() throws Exception {
        inTempDir(dir -> {
            Path template = dir.resolve("v.pgt");
            Files.writeString(template, "##TEMPLATE-NAME 'T'\n##SYSTEM-VERSION 'GOLD 5.0'\nx\n");
            Outcome o = run("skeleton", "--info", template.toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.out().replace("\r\n", "\n").contains("System version : GOLD 5.0\n"), o.out());
        });
    }

    @Test
    void generatesFromACompiledGrammar() throws Exception {
        inTempDir(dir -> {
            Path out = dir.resolve("Calc.cs");
            Outcome o = run("skeleton", "templates/C-Sharp_-_Calitha.pgt", "lang/calc.cgt", "-o", out.toString(), "--eol", "lf");
            assertEquals(0, o.code(), o.err());
            assertTrue(o.out().contains("Saving skeleton program to"), o.out());
            String code = Files.readString(out);
            assertTrue(code.contains("SYMBOL_ADD_EXP"), code);
            assertEquals(-1, code.indexOf('\r'));
        });
    }

    @Test
    void compilesAGrammarSourceOnTheFly() throws Exception {
        inTempDir(dir -> {
            Path out = dir.resolve("calc.h");
            Outcome o = run("skeleton", "templates/C_-_Defines.pgt", "lang/calc.grm", "-o", out.toString(), "--eol", "lf");
            assertEquals(0, o.code(), o.err());
            assertTrue(Files.readString(out).contains("#define PS_VALUE_LPAREN_RPAREN"));
        });
    }

    @Test
    void lineEndingsAndEncodingCanBeChosen() throws Exception {
        inTempDir(dir -> {
            Path crlf = dir.resolve("a.txt");
            assertEquals(0, run("skeleton", "templates/Generic_-_Constants_Only.pgt", "lang/calc.cgt", "-o", crlf.toString(), "--eol", "crlf").code());
            String text = Files.readString(crlf);
            assertTrue(text.contains("\r\n"));
            assertFalse(text.replace("\r\n", "").contains("\n"), "every LF is part of a CRLF");

            // Generic - All Tables has non-breaking spaces: one byte in Latin-1, two in UTF-8.
            Path latin1 = dir.resolve("l.txt");
            Path utf8 = dir.resolve("u.txt");
            assertEquals(0, run("skeleton", "templates/Generic_-_All_Tables.pgt", "lang/calc.cgt", "-o", latin1.toString(), "--charset", "ISO-8859-1").code());
            assertEquals(0, run("skeleton", "templates/Generic_-_All_Tables.pgt", "lang/calc.cgt", "-o", utf8.toString()).code());
            assertTrue(Files.size(utf8) > Files.size(latin1));
            byte[] bytes = Files.readAllBytes(latin1);
            boolean hasLatin1Nbsp = false;
            for (byte b : bytes) {
                hasLatin1Nbsp |= (b & 0xFF) == 0xA0;
            }
            assertTrue(hasLatin1Nbsp);
        });
    }

    @Test
    void templateWarningsAreShown() throws Exception {
        inTempDir(dir -> {
            Path template = dir.resolve("w.pgt");
            Files.writeString(template, "##FILE-EXTENSION 'txt'\n##END-SYMBOL\nhello\n");
            Path out = dir.resolve("o.txt");
            Outcome o = run("skeleton", template.toString(), "lang/calc.cgt", "-o", out.toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.err().contains("'##END-SYMBOL' is not a known tag"), o.err());
        });
    }

    @Test
    void malformedTemplatesAreReportedWithTheirLine() throws Exception {
        inTempDir(dir -> {
            Path template = dir.resolve("bad.pgt");
            Files.writeString(template, "ok\n##SYMBOLS\nx\n");
            Outcome o = run("skeleton", template.toString(), "lang/calc.cgt", "-o", dir.resolve("o.txt").toString());
            assertEquals(1, o.code());
            assertTrue(o.err().contains("bad.pgt(2): ##SYMBOLS block is never closed"), o.err());
            assertFalse(Files.exists(dir.resolve("o.txt")));
        });
    }

    @Test
    void badInputIsRejected() {
        assertEquals(0, run("skeleton").code());
        assertEquals(0, run("skeleton", "--help").code());
        assertEquals(1, run("skeleton", "only-one.pgt").code());
        assertEquals(1, run("skeleton", "--info", "a.pgt", "b.pgt").code());
        assertEquals(1, run("skeleton", "--bogus").code());
        assertEquals(1, run("skeleton", "templates/nope.pgt", "lang/calc.cgt").code());
        assertEquals(1, run("skeleton", "templates/C_-_Defines.pgt", "lang/nope.cgt").code());
        assertEquals(1, run("skeleton", "templates/C_-_Defines.pgt", "lang/calc.cgt", "--eol", "mac").code());
        assertEquals(1, run("skeleton", "templates/C_-_Defines.pgt", "lang/calc.cgt", "--charset", "no-such-charset").code());
    }

    @Test
    void aGrammarThatDoesNotCompileIsReported() throws Exception {
        inTempDir(dir -> {
            Path grammar = dir.resolve("bad.grm");
            Files.writeString(grammar, "\"Start Symbol\" = <S>\n<S> ::= <Missing>\n");
            Outcome o = run("skeleton", "templates/C_-_Defines.pgt", grammar.toString(), "-o", dir.resolve("o.h").toString());
            assertEquals(1, o.code());
            assertTrue(o.err().contains("never defined"), o.err());
        });
    }
}
