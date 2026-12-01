package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.tools.GrmcAllCommand;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GrmcAllCommandTest {
    private static final String VALID = """
            "Start Symbol" = <S>
            <S> ::= 'a'
            """;
    private static final String UNDEFINED_NONTERMINAL = """
            "Start Symbol" = <S>
            <S> ::= <Missing>
            """;

    private static ToolTestSupport.Outcome run(String... args) {
        return ToolTestSupport.run(new GrmcAllCommand(), args);
    }

    @Test
    void reportsEveryGrammarInTheFolder() throws Exception {
        Path folder = ToolTestSupport.folder();
        ToolTestSupport.write(folder, "good.grm", VALID);
        ToolTestSupport.write(folder, "sub/bad.grm", UNDEFINED_NONTERMINAL);
        Path report = folder.resolve("report.txt");

        var o = run("--dir", folder.toString(), "--out", report.toString());

        assertEquals(1, o.code(), o.err());
        String text = Files.readString(report);
        assertTrue(text.contains("Grammars: 2  OK: 1  Failed: 1  Crashed: 0"), text);
        assertTrue(text.contains("good.grm"), text);
        assertTrue(text.contains("== " + Path.of("sub", "bad.grm") + " (FAILED)"), text);
        assertTrue(text.contains("never defined"), text);
    }

    @Test
    void succeedsWhenAllGrammarsCompile() throws Exception {
        Path folder = ToolTestSupport.folder();
        ToolTestSupport.write(folder, "good.grm", VALID);
        Path report = folder.resolve("report.txt");

        var o = run("-d", folder.toString(), "-o", report.toString());

        assertEquals(0, o.code(), o.err());
        assertTrue(o.out().contains("Compiled 1 grammar(s), 0 failed"), o.out());
    }

    @Test
    void savesCgtFilesNextToTheGrammarsByDefault() throws Exception {
        Path folder = ToolTestSupport.folder();
        ToolTestSupport.write(folder, "sub/good.grm", VALID);
        ToolTestSupport.write(folder, "bad.grm", UNDEFINED_NONTERMINAL);

        run("-d", folder.toString(), "-o", folder.resolve("report.txt").toString());

        assertTrue(Files.exists(folder.resolve("sub").resolve("good.cgt")));
        assertFalse(Files.exists(folder.resolve("bad.cgt")));
    }

    @Test
    void savesCgtFilesInTheRequestedFolderKeepingSubfolders() throws Exception {
        Path folder = ToolTestSupport.folder();
        Path cgtFolder = ToolTestSupport.folder().resolve("out");
        ToolTestSupport.write(folder, "sub/good.grm", VALID);

        var o = run("-d", folder.toString(), "-c", cgtFolder.toString(), "-o", folder.resolve("report.txt").toString());

        assertEquals(0, o.code(), o.err());
        assertTrue(Files.exists(cgtFolder.resolve("sub").resolve("good.cgt")));
        assertFalse(Files.exists(folder.resolve("sub").resolve("good.cgt")));
    }

    @Test
    void verboseModeShowsProgressOfEachGrammar() throws Exception {
        Path folder = ToolTestSupport.folder();
        Path grammar = ToolTestSupport.write(folder, "good.grm", VALID);

        var o = run("-v", "-d", folder.toString(), "-o", folder.resolve("report.txt").toString());

        assertEquals(0, o.code(), o.err());
        assertTrue(o.out().contains("== " + grammar), o.out());
        assertTrue(o.out().contains("Generating LALR table...done"), o.out());
    }

    @Test
    void aMissingFolderIsAnError() {
        var o = run("--dir", "no-such-folder-here");

        assertEquals(1, o.code());
        assertTrue(o.err().contains("Not a folder"), o.err());
    }
}
