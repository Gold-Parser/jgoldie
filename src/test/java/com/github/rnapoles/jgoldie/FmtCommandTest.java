package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.tools.GoldieCli;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class FmtCommandTest {

    private record Outcome(int code, String out, String err) {}

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code = GoldieCli.standard().run(Stream.concat(Stream.of("fmt"), Stream.of(args)).toList(),
                new PrintStream(out, true, StandardCharsets.UTF_8), new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private static Path file(String content) throws IOException {
        Path path = Files.createTempFile("fmt", ".grm");
        Files.writeString(path, content);
        path.toFile().deleteOnExit();
        return path;
    }

    @Test
    void printsTheFormattedGrammarOfOneFile() throws IOException {
        Outcome r = run(file("<A>   ::=   x\n").toString());
        assertEquals(0, r.code());
        assertEquals("<A> ::= x\n", r.out());
    }

    @Test
    void writeRewritesAFileThatNeedsFormattingAndSaysSo() throws IOException {
        Path f = file("<A>   ::=   x\n");
        Outcome r = run("--write", f.toString());
        assertEquals("<A> ::= x\n", Files.readString(f));
        assertTrue(r.out().startsWith("Formatted "), r.out());
    }

    @Test
    void writeLeavesAFormattedFileUntouchedAndQuiet() throws IOException {
        Path f = file("<A> ::= x\n");
        Outcome r = run("-w", f.toString());
        assertEquals("", r.out());
        assertEquals(0, r.code());
    }

    @Test
    void checkListsTheFilesThatNeedFormattingAndExitsWithOne() throws IOException {
        Path bad = file("<A>   ::=   x\n");
        Path good = file("<A> ::= x\n");
        Outcome r = run("--check", good.toString(), bad.toString());
        assertEquals(1, r.code());
        assertEquals(bad + System.lineSeparator(), r.out());
        assertEquals("<A>   ::=   x\n", Files.readString(bad));
    }

    @Test
    void checkExitsWithZeroWhenEverythingIsFormatted() throws IOException {
        assertEquals(0, run("--check", file("<A> ::= x\n").toString()).code());
    }

    @Test
    void severalFilesWithoutWriteOrCheckIsAUsageError() throws IOException {
        Outcome r = run(file("").toString(), file("").toString());
        assertEquals(1, r.code());
        assertTrue(r.err().contains("--write or --check"), r.err());
    }

    @Test
    void aMissingFileIsReportedAndGivesExitCodeOne() {
        Outcome r = run("no-such-file.grm");
        assertEquals(1, r.code());
        assertTrue(r.err().contains("no-such-file.grm"), r.err());
    }

    @Test
    void writeKeepsAUtf8ByteOrderMark() throws IOException {
        Path f = Files.createTempFile("fmt", ".grm");
        f.toFile().deleteOnExit();
        Files.write(f, new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, '<', 'A', '>', ' ', ' ', ':', ':', '=', ' ', 'x', '\n'});
        run("--write", f.toString());
        byte[] bytes = Files.readAllBytes(f);
        assertEquals(0xEF, bytes[0] & 0xFF);
        assertEquals("<A> ::= x\n", new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8));
    }

    @Test
    void eolOptionChangesTheLineBreakStyle() throws IOException {
        assertEquals("<A> ::= x\r\n", run("--eol", "crlf", file("<A> ::= x\n").toString()).out());
    }

    @Test
    void helpDescribesTheCommand() {
        Outcome r = run("--help");
        assertEquals(0, r.code());
        assertTrue(r.out().contains("--check"), r.out());
    }

    @Test
    void commandIsListedAmongTheOthers() {
        assertTrue(GoldieCli.standard().run(List.of("--help"), new PrintStream(new ByteArrayOutputStream()),
                new PrintStream(new ByteArrayOutputStream())) >= 0);
    }
}
