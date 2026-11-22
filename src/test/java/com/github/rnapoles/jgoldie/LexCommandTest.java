package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.tools.GoldieCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class LexCommandTest {

    private record Outcome(int code, String out, String err) {}

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(Stream.concat(Stream.of("lex"), Stream.of(args)).toList(),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static List<String> lines(String text) {
        return text.lines().toList();
    }

    @Test
    void listsTokensWithPositionsAndAcceptingTerminal() {
        Outcome r = run("lang/calc.grm", "--text", "1 + 22");
        assertEquals(0, r.code());
        List<String> lines = lines(r.out());
        assertEquals(6, lines.size());
        assertTrue(lines.get(0).matches("1:1-1:2\\s+\\[0,1\\)\\s+Number\\s+\"1\""), lines.get(0));
        assertTrue(lines.get(2).matches("1:3-1:4\\s+\\[2,3\\)\\s+\\+\\s+\"\\+\""), lines.get(2));
        assertTrue(lines.get(4).matches("1:5-1:7\\s+\\[4,6\\)\\s+Number\\s+\"22\""), lines.get(4));
        assertTrue(lines.get(5).contains("EOF (EOF)"), lines.get(5));
    }

    @Test
    void significantHidesWhitespaceAndNoEofHidesEof() {
        Outcome r = run("lang/calc.cgt", "--text", "1 + 2", "-s", "--no-eof");
        assertEquals(3, lines(r.out()).size());
        assertTrue(!r.out().contains("Whitespace") && !r.out().contains("EOF"));
    }

    @Test
    void lexicalErrorsAreListedAndGiveExitCodeOne() {
        Outcome r = run("lang/calc.cgt", "--text", "1 $ 2", "--errors-only");
        assertEquals(1, r.code());
        assertEquals(1, lines(r.out()).size());
        assertTrue(r.out().contains("Error (Error)") && r.out().contains("\"$\""), r.out());
        assertTrue(r.err().contains("1 lexical error(s)"), r.err());
    }

    @Test
    void escapesControlCharactersAndUnescapesText() {
        Outcome r = run("lang/calc.cgt", "--text", "1\\n2");
        assertTrue(r.out().contains("\"\\n\""), r.out());
        assertTrue(r.out().contains("2:1-2:2"), r.out());
    }

    @Test
    void usageErrors() {
        assertEquals(1, run("--text", "x").code());
        assertEquals(1, run("lang/calc.cgt", "a", "b").code());
        assertEquals(0, run("--help").code());
    }
}
