package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.io.SourceReader;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The grammars in lang/samples compile, and each parses the example input that sits next to it. */
class SampleGrammarsTest {
    private static final Path DIR = Path.of("lang", "samples");

    private static CompilationResult compile(String grammar) {
        Path file = DIR.resolve(grammar);
        return new GrammarCompiler().compile(SourceReader.readFile(file), file.toString());
    }

    private static void assertParses(String grammar, String input) {
        GoldEngine engine = GoldEngine.of(compile(grammar).language());
        engine.parse(SourceReader.readFile(DIR.resolve(input)), input);
    }

    @Test
    void greetingParsesItsExample() {
        assertParses("greeting.grm", "greeting.txt");
    }

    @Test
    void expressionsParsesItsExample() {
        assertParses("expressions.grm", "expressions.expr");
    }

    @Test
    void configParsesItsExampleWithSignificantNewlines() {
        assertParses("config.grm", "config.ini");
    }

    @Test
    void jsonParsesItsExample() {
        assertParses("json.grm", "data.json");
    }

    @Test
    void miniSqlParsesItsExampleInAnyCase() {
        assertParses("mini-sql.grm", "query.sql");
    }

    @Test
    void charCodesLexesItsExampleWithoutErrors() {
        GoldEngine engine = GoldEngine.of(compile("charcodes.grm").language());
        assertFalse(engine.lex(SourceReader.readFile(DIR.resolve("charcodes.txt"))).hasErrors());
    }

    @Test
    void configRejectsAStatementWithoutItsLineBreakAtTheEnd() {
        GoldEngine engine = GoldEngine.of(compile("config.grm").language());
        assertThrows(RuntimeException.class, () -> engine.parse("a = 1", "x"));
    }

    @Test
    void danglingElseSampleReportsAShiftReduceConflict() {
        assertTrue(compile("dangling-else.grm").diagnostics().reports().stream()
                .anyMatch(d -> d.message().contains("Shift-Reduce conflict")));
    }

    @Test
    void fixedDanglingElseSampleHasNoConflict() {
        assertTrue(compile("dangling-else-fixed.grm").diagnostics().reports().isEmpty());
    }

    @Test
    void fixedDanglingElseParsesTheNestedIf() {
        assertParses("dangling-else-fixed.grm", "if.txt");
    }

    @Test
    void brokenSampleFailsToCompile() {
        GrammarCompileException e = assertThrows(GrammarCompileException.class,
                () -> compile("errors/broken.grm"));
        assertEquals(2, e.reports().stream().filter(d -> d.isError()).count());
    }
}
