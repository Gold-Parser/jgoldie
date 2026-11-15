package com.semitwist.goldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.semitwist.goldie.cgt.CgtLanguageLoader;
import com.semitwist.goldie.tools.CgtDumper;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class CgtDumperTest {

    /**
     * lang/calc.cgt.txt was produced by the original D "dumpcgt" tool on Windows, so matching it
     * byte-for-byte (CRLF line endings included) proves the Java dump is faithful.
     */
    @Test
    void matchesTheOriginalToolsOutputByteForByte() throws Exception {
        var language = new CgtLanguageLoader().load(Files.newInputStream(TestLanguages.lang("calc.cgt")), "calc.cgt");

        StringWriter out = new StringWriter();
        new CgtDumper(out, "\r\n").dump(language, true);

        byte[] expected = Files.readAllBytes(TestLanguages.lang("calc.cgt.txt"));
        byte[] actual = out.toString().getBytes(StandardCharsets.UTF_8);
        assertEquals(expected.length, actual.length);
        assertTrue(Arrays.equals(expected, actual), "dump differs from lang/calc.cgt.txt");
    }

    @Test
    void canOmitTheFilenameLine() throws Exception {
        var language = new CgtLanguageLoader().load(TestLanguages.lang("calc.cgt"));
        StringWriter out = new StringWriter();
        new CgtDumper(out, "\n").dump(language, false);
        assertTrue(out.toString().startsWith("Name    : Calc\n"));
    }
}
