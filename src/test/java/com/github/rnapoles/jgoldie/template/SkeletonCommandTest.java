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
            Outcome o = run("skeleton", "lang/calc.cgt", "templates/C-Sharp_-_Calitha.pgt", "-o", out.toString(), "--eol", "lf");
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
            Outcome o = run("skeleton", "lang/calc.grm", "templates/C_-_Defines.pgt", "-o", out.toString(), "--eol", "lf");
            assertEquals(0, o.code(), o.err());
            assertTrue(Files.readString(out).contains("#define PS_VALUE_LPAREN_RPAREN"));
        });
    }

    @Test
    void lineEndingsAndEncodingCanBeChosen() throws Exception {
        inTempDir(dir -> {
            Path crlf = dir.resolve("a.txt");
            assertEquals(0, run("skeleton", "lang/calc.cgt", "templates/Generic_-_Constants_Only.pgt", "-o", crlf.toString(), "--eol", "crlf").code());
            String text = Files.readString(crlf);
            assertTrue(text.contains("\r\n"));
            assertFalse(text.replace("\r\n", "").contains("\n"), "every LF is part of a CRLF");

            // Generic - All Tables has non-breaking spaces: one byte in Latin-1, two in UTF-8.
            Path latin1 = dir.resolve("l.txt");
            Path utf8 = dir.resolve("u.txt");
            assertEquals(0, run("skeleton", "lang/calc.cgt", "templates/Generic_-_All_Tables.pgt", "-o", latin1.toString(), "--charset", "ISO-8859-1").code());
            assertEquals(0, run("skeleton", "lang/calc.cgt", "templates/Generic_-_All_Tables.pgt", "-o", utf8.toString()).code());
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
            Outcome o = run("skeleton", "lang/calc.cgt", template.toString(), "-o", out.toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.err().contains("'##END-SYMBOL' is not a known tag"), o.err());
        });
    }

    @Test
    void malformedTemplatesAreReportedWithTheirLine() throws Exception {
        inTempDir(dir -> {
            Path template = dir.resolve("bad.pgt");
            Files.writeString(template, "ok\n##SYMBOLS\nx\n");
            Outcome o = run("skeleton", "lang/calc.cgt", template.toString(), "-o", dir.resolve("o.txt").toString());
            assertEquals(1, o.code());
            assertTrue(o.err().contains("bad.pgt(2): ##SYMBOLS block is never closed"), o.err());
            assertFalse(Files.exists(dir.resolve("o.txt")));
        });
    }

    @Test
    void badInputIsRejected() {
        assertEquals(0, run("skeleton").code());
        assertEquals(0, run("skeleton", "--help").code());
        assertEquals(2, run("skeleton", "only-one.pgt").code());
        assertEquals(2, run("skeleton", "--info", "a.pgt", "b.pgt").code());
        assertEquals(2, run("skeleton", "--bogus").code());
        assertEquals(1, run("skeleton", "lang/calc.cgt", "templates/nope.pgt").code());
        assertEquals(1, run("skeleton", "lang/nope.cgt", "templates/C_-_Defines.pgt").code());
        assertEquals(2, run("skeleton", "lang/calc.cgt", "templates/C_-_Defines.pgt", "--eol", "mac").code());
        assertEquals(2, run("skeleton", "lang/calc.cgt", "templates/C_-_Defines.pgt", "--charset", "no-such-charset").code());
    }

    @Test
    void identifierOptionsOverrideAPgtTemplateOnTheFly() throws Exception {
        inTempDir(dir -> {
            Path out = dir.resolve("Calc.cs");
            Outcome o = run("skeleton", "lang/calc.cgt", "templates/C-Sharp_-_Calitha.pgt", "-o", out.toString(),
                    "--id-case", "Lowercase", "--id-separator", "-", "--symbol-prefix", "sym");
            assertEquals(0, o.code(), o.err());
            String code = Files.readString(out);
            assertTrue(code.contains("sym-add-exp"), code);
            assertFalse(code.contains("SYMBOL_ADD_EXP"), code);
        });
    }

    @Test
    void noRuleBodyShortensRuleIdentifiers() throws Exception {
        inTempDir(dir -> {
            Path withBody = dir.resolve("a.cs");
            Path headOnly = dir.resolve("b.cs");
            assertEquals(0, run("skeleton", "lang/calc.cgt", "templates/C-Sharp_-_Calitha.pgt", "-o", withBody.toString()).code());
            assertEquals(0, run("skeleton", "lang/calc.cgt", "templates/C-Sharp_-_Calitha.pgt", "-o", headOnly.toString(), "--no-rule-body").code());
            assertTrue(Files.readString(withBody).contains("RULE_ADD_EXP_PLUS"));
            assertFalse(Files.readString(headOnly).contains("RULE_ADD_EXP_PLUS"));
        });
    }

    @Test
    void unsupportedTemplateExtensionsAreRejected() {
        Outcome o = run("skeleton", "lang/calc.cgt", "template.txt");
        assertEquals(1, o.code());
        assertTrue(o.err().contains("supported: .peb, .pebble, .pgt"), o.err());
    }

    @Test
    void listShowsTemplatesSortedByLanguageAndWritesMarkdown() throws Exception {
        inTempDir(dir -> {
            Path markdown = dir.resolve("t.md");
            Outcome o = run("skeleton", "--list", "--templates-dir", "templates", "--language", "ansi c", "--markdown", markdown.toString());
            assertEquals(0, o.code(), o.err());
            assertTrue(o.out().contains("C_-_Defines.pgt"), o.out());
            assertFalse(o.out().contains("XML.pgt"), o.out());
            assertTrue(o.out().startsWith("┌"), o.out());
            assertTrue(o.out().contains("│ Language"), o.out());
            assertTrue(o.out().contains(" templates in templates"), o.out());
            String md = Files.readString(markdown);
            assertTrue(md.startsWith("| Language | Template | Engine | Version | Ext | File |\n"), md);
            assertTrue(md.contains("C_-_Defines.peb"), md);
        });
        assertEquals(0, run("skeleton", "--list", "--file", "xml").code());
        assertEquals(1, run("skeleton", "--list", "--templates-dir", "no-such-dir").code());
        assertEquals(2, run("skeleton", "--list", "--info", "a.pgt").code());
    }

    @Test
    void conflictsShiftWarnsAndStrictFails() throws Exception {
        inTempDir(dir -> {
            Path grammar = dir.resolve("amb.grm");
            Files.writeString(grammar, String.join("\n",
                    "\"Start Symbol\" = <E>", "{Digit} = {Number}", "n = {Digit}+",
                    "<E> ::= <E> '+' <E> | n", ""));
            Path out = dir.resolve("o.h");
            Outcome shift = run("skeleton", grammar.toString(), "templates/C_-_Defines.pgt", "-o", out.toString());
            assertEquals(0, shift.code(), shift.err());
            Files.delete(out);
            Outcome strict = run("skeleton", grammar.toString(), "templates/C_-_Defines.pgt", "-o", out.toString(),
                    "--conflicts", "strict");
            assertEquals(1, strict.code());
            assertFalse(Files.exists(out));
            assertEquals(2, run("skeleton", grammar.toString(), "templates/C_-_Defines.pgt", "--conflicts", "x").code());
        });
    }

    @Test
    void aGrammarThatDoesNotCompileIsReported() throws Exception {
        inTempDir(dir -> {
            Path grammar = dir.resolve("bad.grm");
            Files.writeString(grammar, "\"Start Symbol\" = <S>\n<S> ::= <Missing>\n");
            Outcome o = run("skeleton", grammar.toString(), "templates/C_-_Defines.pgt", "-o", dir.resolve("o.h").toString());
            assertEquals(1, o.code());
            assertTrue(o.err().contains("never defined"), o.err());
        });
    }
}
