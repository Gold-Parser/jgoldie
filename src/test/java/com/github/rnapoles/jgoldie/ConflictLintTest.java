package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.lint.GrammarLinter;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Check;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Finding;
import com.github.rnapoles.jgoldie.tools.GoldieCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The conflict lint check: each LALR conflict with the shortest input that causes it. */
class ConflictLintTest {

    static final String AMBIGUOUS_SUM = """
            "Start Symbol" = <E>
            Number = {Digit}+

            <E> ::= <E> '+' <E>
                  | Number
            """;

    static final String REDUCE_REDUCE = """
            "Start Symbol" = <S>
            Id = {Letter}+

            <S> ::= <A> | <B>
            <A> ::= Id
            <B> ::= Id
            """;

    private static List<Finding> conflicts(String grammar) {
        CompilationResult result = new GrammarCompiler().compile(grammar, "t.grm");
        return GrammarLinter.lint(result.language(), EnumSet.of(Check.CONFLICT), result.analysis().orElseThrow());
    }

    @Test
    void shiftReduceConflictShowsTheShortestInputAndBothActions() {
        List<Finding> found = conflicts(AMBIGUOUS_SUM);
        assertEquals(1, found.size());
        String message = found.get(0).message();
        assertTrue(message.startsWith("shift/reduce conflict in state"), message);
        assertTrue(message.contains("after:   Number + Number"), message);
        assertTrue(message.contains("shift:   <E> ::= <E> . + <E>"), message);
        assertTrue(message.contains("reduce:  <E> ::= <E> + <E> ."), message);
        assertEquals("<E>", found.get(0).symbol());
    }

    @Test
    void reduceReduceConflictListsBothReductions() {
        List<Finding> found = conflicts(REDUCE_REDUCE);
        assertEquals(1, found.size());
        String message = found.get(0).message();
        assertTrue(message.startsWith("reduce/reduce conflict in state"), message);
        assertTrue(message.contains("after:   Id"), message);
        assertTrue(message.contains("reduce:  <A> ::= Id ."), message);
        assertTrue(message.contains("reduce:  <B> ::= Id ."), message);
        assertFalse(message.contains("shift:"), message);
    }

    @Test
    void aGrammarWithoutConflictsHasNoConflictFindings() {
        assertEquals(List.of(), conflicts("\"Start Symbol\" = <S>\nId = {Letter}+\n<S> ::= Id Id\n"));
    }

    @Test
    void withoutTheAnalysisTheCheckFindsNothing() {
        var language = new GrammarCompiler().compile(AMBIGUOUS_SUM, "t.grm").language();
        assertEquals(List.of(), GrammarLinter.lint(language, EnumSet.of(Check.CONFLICT)));
    }

    @Test
    void lintCommandReportsTheConflictOnTheRuleLine(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("sum.grm");
        Files.writeString(file, AMBIGUOUS_SUM);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(List.of("lint", "--skip", "left-recursion", file.toString()),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(new ByteArrayOutputStream()));
        String text = out.toString(StandardCharsets.UTF_8);
        assertEquals(1, code);
        assertTrue(text.contains("shift/reduce conflict"), text);
        assertTrue(text.contains("after:   Number + Number"), text);
        assertTrue(text.contains(":4:1"), text);
    }

    @Test
    void conflictCheckCanBeSkipped(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("sum.grm");
        Files.writeString(file, AMBIGUOUS_SUM);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(List.of("lint", "--skip", "left-recursion,conflict", file.toString()),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(new ByteArrayOutputStream()));
        assertEquals(0, code, out.toString(StandardCharsets.UTF_8));
    }
}
