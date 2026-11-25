package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.ToolTestSupport.Outcome;
import com.github.rnapoles.jgoldie.tools.LexCommand;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** {@code goldie lex <language> <folder>}: the tokens of every file under a header. */
class LexFolderTest {
    @Test
    void listsEachFileUnderItsHeaderWithTotals() {
        Path dir = ToolTestSupport.folder();
        ToolTestSupport.write(dir, "a.calc", "1 + 2");
        ToolTestSupport.write(dir, "b.calc", "3 $ 4");
        Outcome r = ToolTestSupport.run(new LexCommand(), "lang/calc.grm", dir.toString(), "-s");
        assertEquals(1, r.code());
        assertTrue(r.out().contains("== " + dir.resolve("a.calc") + " =="), r.out());
        assertTrue(r.out().contains("== " + dir.resolve("b.calc") + " =="), r.out());
        assertTrue(r.out().contains("1 clean, 1 with lexical errors, 0 skipped"), r.out());
    }
}
