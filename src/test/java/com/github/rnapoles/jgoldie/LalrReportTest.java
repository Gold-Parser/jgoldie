package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.CompilerOptions;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.io.SourceReader;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class LalrReportTest {

    private static String grammar(String... lines) {
        return String.join("\n", lines) + "\n";
    }

    private static CompilationResult compile(String text, CompilerOptions options) {
        return new GrammarCompiler(options).compile(text, "t.grm");
    }

    private static String report(String text) {
        return compile(text, CompilerOptions.defaults().withReport(true)).report().orElseThrow();
    }

    private static final String DANGLING_ELSE = grammar("\"Name\" = 'Dangling'", "\"Start Symbol\" = <Stmt>", "Id = {Letter}+",
            "<Stmt> ::= 'if' Id <Stmt> | 'if' Id <Stmt> 'else' <Stmt> | Id");

    private static boolean hasLines(String report, String... lines) {
        return report.contains(String.join("\n", lines));
    }

    @Test
    void aShiftReduceConflictIsExplainedWithAShortestExample() {
        String report = report(DANGLING_ELSE);
        assertTrue(hasLines(report, "Conflicts", "  1 shift/reduce, 0 reduce/reduce"), report);
        assertTrue(hasLines(report,
                "Conflict 1: shift/reduce in state 5, on else",
                "  The parser can shift else and go to state 6, using",
                "      rule 1: <Stmt> ::= if Id <Stmt> . else <Stmt>",
                "  or reduce",
                "      rule 0: <Stmt> ::= if Id <Stmt>",
                "  The parser shifts.",
                "  Shortest input that causes it:",
                "      if Id Id . else"), report);
    }

    @Test
    void aReduceReduceConflictNamesTheRulesAndTheOneTheParserUses() {
        String report = report(grammar("\"Start Symbol\" = <S>", "<S> ::= <A> | <B>", "<A> ::= 'x'", "<B> ::= 'x'"));
        assertTrue(hasLines(report,
                "Conflict 1: reduce/reduce in state 1, on (EOF)",
                "  The parser cannot tell which of these rules to reduce:",
                "      rule 2: <A> ::= x",
                "      rule 3: <B> ::= x",
                "  Goldie's parser reduces by rule 2, the first one listed for it; other engines may choose differently.",
                "  Shortest input that causes it:",
                "      x . (EOF)"), report);
    }

    @Test
    void literalsInExamplesAreQuotedSoTheyCannotBeMistakenForTheMarker() {
        String report = report(grammar("\"Start Symbol\" = <E>", "Id = {Letter}+", "<E> ::= <E> '.' <E> | Id"));
        assertTrue(report.contains("      Id '.' Id . '.'\n"), report);
    }

    @Test
    void theFewestTokensAreUsedEvenWhenAnotherRouteHasFewerSymbols() {
        String report = report(grammar("\"Case Sensitive\" = True", "\"Start Symbol\" = <S>",
                "<S> ::= <N> <T> 'y' | 'p' 'q' 'r' <T> 'y'", "<N> ::= 'a' 'b' 'c' 'd'", "<T> ::= 'x' | 'x' 'y'"));
        assertTrue(report.contains("      p q r x . y\n"), report);
    }

    @Test
    void conflictsAreNumberedAndCountedLikeTheCompilersWarnings() {
        CompilationResult result = compile(SourceReader.readFile(TestLanguages.lang("test-conflicts.grm")),
                CompilerOptions.defaults().withReport(true));
        String report = result.report().orElseThrow();

        Matcher summary = Pattern.compile("  (\\d+) shift/reduce, (\\d+) reduce/reduce").matcher(report);
        assertTrue(summary.find(), report);
        int conflicts = Integer.parseInt(summary.group(1)) + Integer.parseInt(summary.group(2));
        assertEquals(result.diagnostics().warningCount(), conflicts);

        for (int i = 1; i <= conflicts; i++) {
            assertTrue(report.contains("Conflict " + i + ": "), "conflict " + i);
        }
        assertFalse(report.contains("Conflict " + (conflicts + 1) + ": "));
    }

    @Test
    void aGrammarWithoutConflictsSaysSo() {
        String report = report(SourceReader.readFile(TestLanguages.lang("calc.grm")));
        assertTrue(hasLines(report, "Conflicts", "  none"), report);
        assertFalse(report.contains("Conflict 1"));
    }

    @Test
    void theStateWithAConflictIsMarked() {
        String report = report(DANGLING_ELSE);
        String state5 = report.substring(report.indexOf("State 5\n"), report.indexOf("State 6\n"));
        assertTrue(state5.contains("  ! shift/reduce conflict on else (see above)\n"), state5);
    }

    @Test
    void everyStateIsListedWithItsItemsAndActions() {
        CompilationResult result = compile(SourceReader.readFile(TestLanguages.lang("calc.grm")),
                CompilerOptions.defaults().withReport(true));
        String report = result.report().orElseThrow();

        for (int i = 0; i < result.language().lalrStates().size(); i++) {
            assertTrue(report.contains("\nState " + i + "\n"), "state " + i);
        }
        assertTrue(report.contains("  Kernel items\n"));
        assertTrue(report.contains("  Closure items\n"));
        assertTrue(report.contains("shift, and go to state"));
        assertTrue(report.contains("reduce by rule 8: <Value> ::= Number\n"));
        assertTrue(report.contains("(EOF)  accept\n"));
        assertTrue(report.contains("  Gotos\n"));
        assertTrue(report.contains("start  <S'> ::= . <Add Exp> (EOF)\n"), "the augmented start rule is shown");
    }

    @Test
    void theRulesAreListedWithTheirNumbers() {
        String report = report(DANGLING_ELSE);
        assertTrue(hasLines(report, "Rules", "    0  <Stmt> ::= if Id <Stmt>", "    1  <Stmt> ::= if Id <Stmt> else <Stmt>",
                "    2  <Stmt> ::= Id"), report);
    }

    @Test
    void longListsOfLookaheadsAreWrapped() {
        String report = report(SourceReader.readFile(TestLanguages.lang("dlex.grm")));
        assertTrue(report.lines().mapToInt(String::length).max().orElse(0) <= 120, "no very long lines");
        assertTrue(report.contains("\n              "), "continuation lines are indented");
    }

    @Test
    void theReportIsOnlyProducedWhenAskedFor() {
        assertTrue(compile(DANGLING_ELSE, CompilerOptions.defaults()).report().isEmpty());
        assertFalse(CompilerOptions.defaults().report());
        assertTrue(CompilerOptions.defaults().withReport(true).report());
    }

    @Test
    void theReportIsTheSameEveryTime() {
        assertEquals(report(DANGLING_ELSE), report(DANGLING_ELSE));
    }

    @Test
    void theReportDoesNotChangeTheCompiledLanguage() {
        for (String name : List.of("calc", "grm", "dlex")) {
            String text = SourceReader.readFile(TestLanguages.lang(name + ".grm"));
            var plain = compile(text, CompilerOptions.defaults()).language();
            var withReport = compile(text, CompilerOptions.defaults().withReport(true)).language();
            assertEquals(plain.lalrStates(), withReport.lalrStates(), name);
            assertEquals(plain.dfaStates(), withReport.dfaStates(), name);
        }
    }

    @Test
    void worksTogetherWithTheOtherOptions() {
        CompilationResult result = compile(DANGLING_ELSE,
                CompilerOptions.defaults().withReport(true).withGoldCompatibility(true).withMinimizedDfa(true).withDebugInfo(true));
        assertTrue(result.report().orElseThrow().contains("Conflict 1: shift/reduce"));
        assertTrue(result.debug().isPresent());
    }
}
