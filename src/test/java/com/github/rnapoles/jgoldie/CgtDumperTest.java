package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.tools.CgtDumper;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class CgtDumperTest {

    /**
     * src/test/resources/original-dumpcgt/calc.cgt.txt was produced by the original D "dumpcgt" tool on Windows, so matching it
     * byte-for-byte (CRLF line endings included) proves the Java dump is faithful.
     */
    @Test
    void matchesTheOriginalToolsOutputByteForByte() throws Exception {
        var language = new CgtLanguageLoader().load(Files.newInputStream(Path.of("src/test/resources/original-dumpcgt/calc.cgt")), "calc.cgt");

        StringWriter out = new StringWriter();
        new CgtDumper(out, "\r\n").dump(language, true);

        byte[] expected = Files.readAllBytes(Path.of("src/test/resources/original-dumpcgt/calc.cgt.txt"));
        byte[] actual = out.toString().getBytes(StandardCharsets.UTF_8);
        assertEquals(expected.length, actual.length);
        assertTrue(Arrays.equals(expected, actual), "dump differs from src/test/resources/original-dumpcgt/calc.cgt.txt");
    }

    @Test
    void canOmitTheFilenameLine() throws Exception {
        var language = new CgtLanguageLoader().load(TestLanguages.lang("calc.cgt"));
        StringWriter out = new StringWriter();
        new CgtDumper(out, "\n").dump(language, false);
        assertTrue(out.toString().startsWith("Name    : Calc\n"));
    }
}
