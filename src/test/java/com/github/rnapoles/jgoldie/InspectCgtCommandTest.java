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
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class InspectCgtCommandTest {

    private record Outcome(int code, String out, String err) {}

    private static final String GOLD_CALC = "src/test/resources/gold-compiled/calc-gold.cgt";

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(Stream.concat(Stream.of("inspect-cgt"), Stream.of(args)).toList(),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static void deleteRecursively(Path dir) throws Exception {
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        }
    }

    @Test
    void showsEveryRecordAsATreeWithNamesResolved() {
        Outcome o = run(GOLD_CALC);
        assertEquals(0, o.code(), o.err());
        assertTrue(o.out().startsWith(Path.of(GOLD_CALC).toString()), o.out());
        assertTrue(o.out().contains("├─ Summary"), o.out());
        assertTrue(o.out().contains("Records read: 63"), o.out());
        assertTrue(o.out().contains("Start symbol: <Add Exp> (#10)"), o.out());
        assertTrue(o.out().contains("Symbol #10: NonTerminal <Add Exp> (3 rules)"), o.out());
        assertTrue(o.out().contains("Rule #6: <Negate Exp> ::= - <Value>"), o.out());
        assertTrue(o.out().contains("on 'Number' (#9) → shift to state #3"), o.out());
        assertTrue(o.out().contains("reduce rule #8 <Value> ::= Number"), o.out());
    }

    @Test
    void asciiDrawsWithPlainCharacters() {
        Outcome o = run(GOLD_CALC, "--ascii", "--group");
        assertEquals(0, o.code(), o.err());
        assertTrue(o.out().contains("|- Symbols (14)"), o.out());
        assertTrue(o.out().contains("`- "), o.out());
        assertTrue(o.out().chars().allMatch(c -> c < 0x80), "non-ASCII character in --ascii output");
    }

    @Test
    void noResolveShowsBareIndicesAndRawShowsFieldValues() {
        Outcome o = run(GOLD_CALC, "--lalr", "--state", "1", "--no-resolve", "--raw");
        assertEquals(0, o.code(), o.err());
        assertTrue(o.out().contains("LALR state #1 (3 actions)"), o.out());
        assertTrue(o.out().contains("on #4 → shift to state #2"), o.out());
        assertFalse(o.out().contains("LALR state #2"), o.out());
        assertTrue(o.out().contains("raw: L: Int(1) Empty Int(4) Int(1) Int(2) Empty"), o.out());
    }

    @Test
    void sectionOptionsSelectWhatIsShown() {
        Outcome o = run(GOLD_CALC, "--terminals", "--ascii");
        assertTrue(o.out().contains("Terminal '-'"), o.out());
        assertFalse(o.out().contains("NonTerminal"), o.out());
        assertFalse(o.out().contains("Summary"), o.out());
        assertFalse(o.out().contains("Rule #"), o.out());

        Outcome n = run(GOLD_CALC, "-n", "-r");
        assertTrue(n.out().contains("NonTerminal <Value> (2 rules)"), n.out());
        assertFalse(n.out().contains("Terminal '-'"), n.out());
        assertTrue(n.out().contains("Rule #0"), n.out());

        Outcome all = run(GOLD_CALC, "--all");
        assertFalse(all.out().contains("Summary"), all.out());
        assertTrue(all.out().contains("Integrity check: no problems found"), all.out());
        assertTrue(all.out().contains("Single-lexeme terminals (6)"), all.out());

        Outcome summary = run(GOLD_CALC, "--summary", "--no-filename");
        assertTrue(summary.out().startsWith("CGT file"), summary.out());
        assertFalse(summary.out().contains("Rule #"), summary.out());
    }

    @Test
    void flagsListSingleLexemeTerminalsAndSimplifiableRules() {
        Outcome o = run(GOLD_CALC, "--flags");
        assertTrue(o.out().contains("'(' (#4) = \"(\""), o.out());
        assertFalse(o.out().contains("Number' (#9) ="), o.out());
        assertTrue(o.out().contains("Single non-terminal body, can be trimmed (3)"), o.out());
        assertTrue(o.out().contains("Rule #7: <Negate Exp> ::= <Value>"), o.out());
    }

    @Test
    void longCharacterSetListsAreShortenedUnlessFull() {
        Outcome shortened = run("lang/dlex.cgt", "--dfa");
        assertTrue(shortened.out().contains("more ranges)"), shortened.out());
        Outcome full = run("lang/dlex.cgt", "--dfa", "--full");
        assertFalse(full.out().contains("more ranges)"), full.out());
    }

    @Test
    void writesTheTreeToAUtf8File() throws Exception {
        Path dir = Files.createTempDirectory("goldie-inspect");
        try {
            Path file = dir.resolve("calc.txt");
            Outcome o = run(GOLD_CALC, "-o", file.toString());
            assertEquals(0, o.code(), o.err());
            assertEquals("", o.out());
            assertTrue(Files.readString(file, StandardCharsets.UTF_8).contains("└─"));
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void aTruncatedFileStillShowsWhatWasReadAndExitsWithOne() throws Exception {
        Path dir = Files.createTempDirectory("goldie-inspect");
        try {
            byte[] bytes = Files.readAllBytes(Path.of(GOLD_CALC));
            Path cut = dir.resolve("cut.cgt");
            Files.write(cut, Arrays.copyOf(bytes, 300));
            Outcome o = run(cut.toString(), "--all");
            assertEquals(1, o.code());
            assertTrue(o.out().contains("Character set #1: '-'"), o.out());
            assertTrue(o.out().contains("Parsing stopped early: Unexpected end of file after record #"), o.out());
            assertTrue(o.out().contains("Count mismatch"), o.out());
            assertTrue(o.out().contains("Dangling index"), o.out());
            assertTrue(o.out().contains("more (use --check-all"), o.out());

            Outcome everything = run(cut.toString(), "--check", "--check-all");
            assertFalse(everything.out().contains("more (use --check-all"), everything.out());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void aFileThatIsNotACgtStopsAtTheHeader() throws Exception {
        Path dir = Files.createTempDirectory("goldie-inspect");
        try {
            Path bad = dir.resolve("bad.cgt");
            Files.writeString(bad, "not a cgt file at all");
            Outcome o = run(bad.toString());
            assertEquals(1, o.code());
            assertTrue(o.out().contains("Parsing stopped early"), o.out());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void diffOfIdenticalFilesIsEmptyAndExitsWithZero() {
        Outcome o = run(GOLD_CALC, "--diff", GOLD_CALC);
        assertEquals(0, o.code(), o.err());
        assertTrue(o.out().contains("No differences"), o.out());
    }

    @Test
    void diffShowsAddedRemovedAndChangedRecords() {
        Outcome o = run("lang/calc.cgt", "--diff", "lang/list.cgt", "--ascii");
        assertEquals(1, o.code(), o.out());
        assertTrue(o.out().contains("[~] Name"), o.out());
        assertTrue(o.out().contains("- Calc"), o.out());
        assertTrue(o.out().contains("+ List Example"), o.out());
        assertTrue(o.out().contains("[-] Symbol Terminal 'Number'") || o.out().contains("[-] Symbol Terminal"), o.out());
        assertTrue(o.out().contains("[+] "), o.out());
    }

    @Test
    void diffOfDifferentActionOrderIsReportedPerState() throws Exception {
        Path dir = Files.createTempDirectory("goldie-inspect");
        try {
            Path plain = dir.resolve("plain.cgt");
            assertEquals(0, GoldieCli.standard().run(List.of("grmc", "lang/calc.grm", "-o", plain.toString()),
                    new PrintStream(new ByteArrayOutputStream()), new PrintStream(new ByteArrayOutputStream())));
            Outcome o = run(GOLD_CALC, "--diff", plain.toString(), "--lalr");
            assertEquals(1, o.code(), o.out());
            assertTrue(o.out().contains("[~] LALR state #1"), o.out());
            assertTrue(o.out().contains("same entries, in a different order"), o.out());
        } finally {
            deleteRecursively(dir);
        }
    }

    @Test
    void diffIndexMatchesRecordsByIndex() {
        Outcome o = run("lang/calc.cgt", "--diff", "lang/list.cgt", "--diff-index", "--symbols");
        assertEquals(1, o.code(), o.out());
        assertTrue(o.out().contains("Symbol #"), o.out());
        assertTrue(o.out().contains("- name: "), o.out());
    }

    @Test
    void usageErrorsAndUnreadableFilesExitWithTwo() {
        assertEquals(2, run("lang/calc.cgt", "--bogus").code());
        
        assertEquals(2, run("lang/calc.cgt", "--diff-index").code());
        assertEquals(2, run("lang/calc.cgt", "--state", "x").code());
        assertEquals(2, run("a.cgt", "b.cgt").code());
        Outcome missing = run("no-such-file.cgt");
        assertEquals(2, missing.code());
        assertTrue(missing.err().contains("no-such-file.cgt"), missing.err());
        assertEquals(2, run("lang/calc.cgt", "--diff", "no-such-file.cgt").code());
    }

    @Test
    void helpIsShownAndListedAmongTheCommands() {
        Outcome o = run("--help");
        assertEquals(0, o.code());
        assertTrue(o.out().contains("goldie inspect-cgt grammar.cgt --group --raw --ascii"), o.out());
        assertTrue(o.out().contains("--diff-index"), o.out());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        GoldieCli.standard().run(List.of("--help"), new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(new ByteArrayOutputStream()));
        assertTrue(out.toString(StandardCharsets.UTF_8).contains("inspect-cgt"));
    }
}
