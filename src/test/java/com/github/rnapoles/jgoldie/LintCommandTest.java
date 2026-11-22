package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.lint.GrammarLinter;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Check;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Finding;
import com.github.rnapoles.jgoldie.model.Language;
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

class LintCommandTest {

    private record Outcome(int code, String out, String err) {}

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(Stream.concat(Stream.of("lint"), Stream.of(args)).toList(),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static Language compile(String grammar) {
        return new GrammarCompiler().compile(grammar, "t.grm").language();
    }

    private static List<Finding> lint(String grammar, Check check) {
        return GrammarLinter.lint(compile(grammar)).stream().filter(f -> f.check() == check).toList();
    }

    private static void deleteRecursively(Path dir) throws Exception {
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    private static final String HEADER = """
            "Start Symbol" = <S>
            Id = {Letter}+
            Num = {Digit}+
            """;

    @Test
    void aCleanGrammarHasNoFindings() {
        List<Finding> findings = GrammarLinter.lint(compile(HEADER + """
                <S> ::= Id Num
                       | Id
                """.replace("Id\n", "Id Id\n")), EnumSetOf.all());
        assertEquals(List.of(), findings.stream().filter(f -> f.check() != Check.UNUSED_TERMINAL).toList());
    }

    @Test
    void unusedTerminalsAreReported() {
        List<Finding> f = lint(HEADER + "<S> ::= Id\n", Check.UNUSED_TERMINAL);
        assertEquals(1, f.size());
        assertEquals("Num", f.get(0).symbol());
    }

    @Test
    void unreachableNonTerminalsAreReported() {
        List<Finding> f = lint(HEADER + "<S> ::= Id Num\n<Orphan> ::= Id\n", Check.UNREACHABLE);
        assertEquals(1, f.size());
        assertTrue(f.get(0).message().contains("<Orphan>"), f.toString());
    }

    @Test
    void nonProductiveNonTerminalsAreReported() {
        List<Finding> f = lint(HEADER + "<S> ::= Id <Loop> | Id Num\n<Loop> ::= <Loop> Id\n", Check.NON_PRODUCTIVE);
        assertEquals(1, f.size());
        assertTrue(f.get(0).message().contains("<Loop>"), f.toString());
        assertEquals(Diagnostic.Severity.WARNING, f.get(0).severity());

        List<Finding> start = lint(HEADER + "<S> ::= <S> Id\n", Check.NON_PRODUCTIVE);
        assertEquals(Diagnostic.Severity.ERROR, start.get(0).severity());
        assertTrue(start.get(0).message().contains("The start symbol <S>"), start.toString());
    }

    @Test
    void directIndirectAndHiddenLeftRecursionAreTold() {
        List<Finding> direct = lint(HEADER + "<S> ::= <S> Id | Id\n", Check.LEFT_RECURSION);
        assertEquals(1, direct.size());
        assertTrue(direct.get(0).message().contains("directly left-recursive"), direct.toString());

        List<Finding> indirect = lint(HEADER + "<S> ::= <A> Id | Id\n<A> ::= <S> Num\n", Check.LEFT_RECURSION);
        assertEquals(1, indirect.size());
        assertTrue(indirect.get(0).message().contains("Indirect left recursion: <A> -> <S> -> <A>")
                || indirect.get(0).message().contains("Indirect left recursion: <S> -> <A> -> <S>"), indirect.toString());

        List<Finding> hidden = lint(HEADER + "<S> ::= <Opt> <S> Id | Id\n<Opt> ::= Num |\n", Check.LEFT_RECURSION);
        assertEquals(1, hidden.size());
        assertTrue(hidden.get(0).message().contains("hides it"), hidden.toString());

        assertEquals(List.of(), lint(HEADER + "<S> ::= Id <S> | Id\n", Check.LEFT_RECURSION));
    }

    @Test
    void rulesTheTableNeverReducesAreReported() {
        // two identical rules: the reduce/reduce conflict is always resolved for the first
        List<Finding> f = lint(HEADER + "<S> ::= <A> | <B>\n<A> ::= Id\n<B> ::= Id\n", Check.NEVER_REDUCED);
        assertEquals(1, f.size(), f.toString());
        assertTrue(f.get(0).message().contains("<B> ::= Id"), f.toString());
    }

    @Test
    void showsFindingsWithTheirSourceLineAndExitsWithOne() throws Exception {
        Path dir = Files.createTempDirectory("goldie-lint");
        try {
            Path g = dir.resolve("g.grm");
            Files.writeString(g, HEADER + "<S> ::= Id\n<Orphan> ::= Id\n");
            Outcome o = run(g.toString());
            assertEquals(1, o.code(), o.err());
            assertTrue(o.out().contains("warning: <Orphan> cannot be reached"), o.out());
            assertTrue(o.out().contains("5 | <Orphan> ::= Id"), o.out());
            assertTrue(o.out().contains("^^^^^^^^"), o.out());
            assertTrue(o.out().contains("Num"), o.out());
            assertTrue(o.out().contains("finding(s)"), o.out());

            Outcome text = run(g.toString(), "--text-diagnostics");
            assertTrue(text.out().contains("g.grm(5:1): "), text.out());
            Outcome json = run(g.toString(), "--json-diagnostics");
            assertTrue(json.out().contains("\"code\":\"unreachable-nonterminal\""), json.out());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void skipSwitchesChecksOffAndACleanFileExitsWithZero() throws Exception {
        Path dir = Files.createTempDirectory("goldie-lint");
        try {
            Path g = dir.resolve("g.grm");
            Files.writeString(g, HEADER + "<S> ::= <S> Id Num | Id\n");
            assertEquals(1, run(g.toString()).code());
            Outcome skipped = run(g.toString(), "--skip", "left-recursion");
            assertEquals(0, skipped.code(), skipped.out());
            assertTrue(skipped.out().contains("No problems found"), skipped.out());
            assertEquals(2, run(g.toString(), "--skip", "nonsense").code());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void worksOnACompiledCgtToo() {
        Outcome o = run("lang/calc.cgt");
        assertEquals(1, o.code());
        assertTrue(o.out().contains("calc.cgt: warning[left-recursion]: <Add Exp> is directly left-recursive"), o.out());
        assertEquals(0, run("lang/calc.cgt", "--skip", "left-recursion").code());
    }

    @Test
    void aGrammarThatDoesNotCompileCannotBeChecked() throws Exception {
        Path dir = Files.createTempDirectory("goldie-lint");
        try {
            Path g = dir.resolve("bad.grm");
            Files.writeString(g, "\"Start Symbol\" = <S>\n<S> ::= <Missing>\n");
            Outcome o = run(g.toString());
            assertEquals(2, o.code());
            assertTrue(o.err().contains("does not compile"), o.err());
        } finally {
            deleteRecursively(dir);
        }
        assertEquals(2, run("a.grm", "b.grm").code());
        assertEquals(0, run("--help").code());
        assertFalse(run("--help").out().isEmpty());
    }

    private static final class EnumSetOf {
        static java.util.Set<Check> all() {
            return java.util.EnumSet.allOf(Check.class);
        }
    }
}
