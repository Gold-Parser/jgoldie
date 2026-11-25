package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.ToolTestSupport.Outcome;
import com.github.rnapoles.jgoldie.tools.LexCommand;
import com.github.rnapoles.jgoldie.tools.ParseCommand;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** {@code --watch} runs again when the source changes; the system properties make it stop after two runs. */
class WatchModeTest {
    private static Outcome watchWhileEditing(com.github.rnapoles.jgoldie.tools.Command command, Path source,
                                             String newText, String... args) throws Exception {
        System.setProperty("goldie.watch.interval", "30");
        System.setProperty("goldie.watch.max-runs", "2");
        try {
            Thread editor = new Thread(() -> {
                try {
                    Thread.sleep(300);
                    java.nio.file.Files.writeString(source, newText);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            editor.start();
            Outcome r = ToolTestSupport.run(command, args);
            editor.join();
            return r;
        } finally {
            System.clearProperty("goldie.watch.interval");
            System.clearProperty("goldie.watch.max-runs");
        }
    }

    @Test
    void parseRunsAgainAfterTheSourceIsFixed() throws Exception {
        Path dir = ToolTestSupport.folder();
        Path source = ToolTestSupport.write(dir, "t.calc", "1 + ");
        Outcome r = watchWhileEditing(new ParseCommand(), source, "1 + 2 * 3 ---",
                source.toString(), "--lang", "lang/calc.grm", "--watch", "--no-pt", "--no-tk");
        assertTrue(r.out().contains("Watching 2 file(s) for changes"), r.out());
        assertTrue(r.out().contains("--- change detected, running again ---"), r.out());
        assertEquals(2L, r.err().lines().filter(l -> l.contains("Error(s)")).count(), r.err());
    }

    @Test
    void lexWithTextWatchesTheLanguageFile() throws Exception {
        Path dir = ToolTestSupport.folder();
        Path grammar = ToolTestSupport.write(dir, "g.grm",
                "\"Start Symbol\" = <S>\nId = {Letter}+\n{WS} = {Whitespace}\nWhitespace = {WS}+\n<S> ::= Id\n");
        Outcome r = watchWhileEditing(new LexCommand(), grammar,
                "\"Start Symbol\" = <S>\nId = {Letter}+ {Digit}*\n{WS} = {Whitespace}\nWhitespace = {WS}+\n<S> ::= Id\n",
                grammar.toString(), "--text", "ab1", "--watch");
        assertTrue(r.out().contains("--- change detected, running again ---"), r.out());
        assertTrue(r.err().contains("1 lexical error(s)"), r.err());
        assertTrue(r.out().lines().filter(l -> l.contains("\"ab1\"")).count() == 1, r.out());
    }

    @Test
    void watchNeedsSomethingToWatch() {
        Outcome r = ToolTestSupport.run(new LexCommand(), "lang/calc.grm", "--watch");
        assertEquals(1, r.code());
        assertTrue(r.err().contains("--watch needs"), r.err());
    }
}
