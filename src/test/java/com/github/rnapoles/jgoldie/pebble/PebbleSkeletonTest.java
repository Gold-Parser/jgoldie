package com.github.rnapoles.jgoldie.pebble;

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

class PebbleSkeletonTest {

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
        Path dir = Files.createTempDirectory("goldie-pebble-cli");
        try {
            body.run(dir);
        } finally {
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }

    private static final String CONSTANTS = String.join("\n",
            "{# @template-name: Java constants #}",
            "{# @language: Java #}",
            "{# @system-version: 5.0 #}",
            "{# @file-extension: java #}",
            "public interface {{ grammar.name | PascalCase }}Symbols {",
            "{% for symbol in symbols %}",
            "    int {{ symbol.id }} = {{ symbol.index }};",
            "{% endfor %}",
            "}",
            "");

    @Test
    void infoDescribesATemplate() throws Exception {
        inTempDir(dir -> {
            Path template = dir.resolve("c.peb");
            Files.writeString(template, CONSTANTS);
            Outcome o = run("skeleton", "--info", template.toString());
            assertEquals(0, o.code(), o.err());
            String out = o.out().replace("\r\n", "\n");
            assertTrue(out.contains("Template       : Java constants\n"), out);
            assertTrue(out.contains("System version : 5.0\n"), out);
            assertTrue(out.contains("File extension : java\n"), out);
        });
    }

    @Test
    void infoShowsTheSettingsOfAConvertedTemplate() throws Exception {
        inTempDir(dir -> {
            Path peb = dir.resolve("Defines.peb");
            assertEquals(0, run("pgt2pebble", "templates/C_-_Constants_Only.pgt", "-o", peb.toString()).code());
            Outcome o = run("skeleton", "--info", peb.toString());
            assertEquals(0, o.code(), o.err());
            String out = o.out().replace("\r\n", "\n");
            assertTrue(out.contains("File extension : c\nID case        : UPPER\nID separator   : '_'\n"
                    + "Symbol prefix  : 'Symbol'\nRule prefix    : 'Rule'\n"
                    + "Converted from : C_-_Constants_Only.pgt\nNotes:\n"), out);
        });
    }

    @Test
    void generatesCodeFromACompiledGrammar() throws Exception {
        inTempDir(dir -> {
            Path template = dir.resolve("c.peb");
            Path out = dir.resolve("Calc.java");
            Files.writeString(template, CONSTANTS);
            Outcome o = run("skeleton", "lang/calc.cgt", template.toString(), "-o", out.toString(), "--eol", "lf");
            assertEquals(0, o.code(), o.err());
            String code = Files.readString(out);
            assertTrue(code.startsWith("public interface CalcSymbols {\n    int Symbol_Eof = 0;\n"), code);
            assertTrue(code.endsWith("    int Symbol_Value = 13;\n}\n"), code);
            assertEquals(-1, code.indexOf('\r'));
        });
    }

    @Test
    void compilesAGrammarSourceOnTheFly() throws Exception {
        inTempDir(dir -> {
            Path template = dir.resolve("c.peb");
            Path out = dir.resolve("out.txt");
            Files.writeString(template, "{{ symbols | length }}");
            assertEquals(0, run("skeleton", "lang/calc.grm", template.toString(), "-o", out.toString()).code());
            assertEquals("14", Files.readString(out));
        });
    }

    @Test
    void identifierOptionsReachTheModel() throws Exception {
        inTempDir(dir -> {
            Path template = dir.resolve("c.peb");
            Path out = dir.resolve("out.txt");
            Files.writeString(template, "{{ symbols[4].id }} {{ rules[0].id }}");
            Outcome o = run("skeleton", "lang/calc.grm", template.toString(), "-o", out.toString(), "--id-case", "Uppercase",
                    "--id-separator", "-", "--symbol-prefix", "S", "--rule-prefix", "R");
            assertEquals(0, o.code(), o.err());
            assertEquals("S-LPAREN R-ADD-EXP-PLUS", Files.readString(out));
        });
    }

    @Test
    void unknownVariablesFail() throws Exception {
        inTempDir(dir -> {
            Path template = dir.resolve("typo.peb");
            Path out = dir.resolve("out.txt");
            Files.writeString(template, "a{{ nothing }}b");
            Outcome strict = run("skeleton", "lang/calc.cgt", template.toString(), "-o", out.toString());
            assertEquals(1, strict.code());
            assertTrue(strict.err().contains("typo.peb"), strict.err());
            assertFalse(Files.exists(out));

            assertEquals(0, run("skeleton", "lang/calc.cgt", template.toString(), "-o", out.toString(), "--lenient").code());
            assertEquals("ab", Files.readString(out));
        });
    }

    @Test
    void aConvertedTemplateGivesTheSameOutputAsTheOriginal() throws Exception {
        inTempDir(dir -> {
            Path peb = dir.resolve("Calitha.peb");
            Path viaPgt = dir.resolve("viaPgt.cs");
            Path viaPebble = dir.resolve("viaPebble.cs");
            assertEquals(0, run("pgt2pebble", "templates/C-Sharp_-_Calitha.pgt", "-o", peb.toString()).code());
            assertEquals(0, run("skeleton", "lang/calc.cgt", "templates/C-Sharp_-_Calitha.pgt", "-o", viaPgt.toString(), "--eol", "lf").code());
            assertEquals(0, run("skeleton", "lang/calc.cgt", peb.toString(), "-o", viaPebble.toString(), "--eol", "lf").code());
            assertEquals(Files.readString(viaPgt), Files.readString(viaPebble));
        });
    }

    @Test
    void badInputIsRejected() {
        assertEquals(2, run("skeleton", "only-one.peb").code());
        assertEquals(1, run("skeleton", "lang/calc.cgt", "missing.peb").code());
        assertEquals(2, run("skeleton", "--id-case", "Shouting", "lang/calc.cgt", "x.peb").code());
        assertEquals(2, run("skeleton", "--eol", "mac", "lang/calc.cgt", "x.peb").code());
    }

    @Test
    void pebbleCommandNoLongerExists() {
        assertEquals(1, run("pebble", "--help").code());
    }
}
