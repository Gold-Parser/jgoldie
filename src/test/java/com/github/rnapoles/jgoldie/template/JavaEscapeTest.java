package com.github.rnapoles.jgoldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.rnapoles.jgoldie.TestJavac;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.github.rnapoles.jgoldie.template.pgt.JavaEscape;
import org.junit.jupiter.api.Test;

class JavaEscapeTest {

    @Test
    void ordinaryTextIsUnchanged() {
        assertEquals("Add Exp ::= <Add Exp> + 1", JavaEscape.apply("Add Exp ::= <Add Exp> + 1"));
        assertEquals("", JavaEscape.apply(""));
    }

    @Test
    void quotesBackslashesAndShortEscapes() {
        assertEquals("say \\\"hi\\\"", JavaEscape.apply("say \"hi\""));
        assertEquals("it\\'s", JavaEscape.apply("it's"));
        assertEquals("a\\\\b", JavaEscape.apply("a\\b"));
        assertEquals("\\n\\r\\t\\b\\f", JavaEscape.apply("\n\r\t\b\f"));
    }

    @Test
    void aBackslashBeforeUIsDefused() {
        assertEquals("\\\\u0041", JavaEscape.apply("\\u0041"));
    }

    @Test
    void otherControlCharactersAreOctalAndNonAsciiIsUnicode() {
        assertEquals("\\000\\003\\037\\177", JavaEscape.apply("\u0000\u0003\u001F\u007F"));
        assertEquals("caf\\u00E9 \\u20AC", JavaEscape.apply("caf\u00e9 \u20AC"));
        assertEquals("\\uD83D\\uDE00", JavaEscape.apply("\uD83D\uDE00"));
    }

    /**
     * The real test: the JDK compiler must read an escaped string back as exactly the original, both as a literal and
     * inside a comment (where a mishandled {@code \}{@code u} sequence is still translated). Strings are random and nasty.
     */
    @Test
    void escapedTextIsReadBackExactlyByTheJavaCompiler() throws Exception {
        Random random = new Random(7);
        String specials = "\\\"'uU0123456789abcdefABCDEF*/\n\r\t \u0000\u0001\u001F\u007F\u0080\u00A0\u00E9\u2028\u20AC\uD800\uDC00\uFFFF";
        List<String> originals = new ArrayList<>();
        originals.add("\\u0041\\u000a\\u0022");
        originals.add("*/ not the end of a comment");
        originals.add("\\");
        originals.add("\\\\");
        originals.add("\"; evil(); \"");
        for (int i = 0; i < 400; i++) {
            StringBuilder sb = new StringBuilder();
            for (int n = random.nextInt(30); n > 0; n--) {
                sb.append(random.nextInt(4) == 0 ? (char) random.nextInt(0x3000) : specials.charAt(random.nextInt(specials.length())));
            }
            originals.add(sb.toString());
        }

        StringBuilder source = new StringBuilder("public class Escaped {\n    public static final String[] VALUES = {\n");
        for (String original : originals) {
            source.append("        \"").append(JavaEscape.apply(original)).append("\", // ").append(JavaEscape.apply(original)).append('\n');
        }
        source.append("    };\n}\n");

        try (TestJavac javac = TestJavac.compile("Escaped", source.toString())) {
            String[] values = (String[]) javac.load("Escaped").getField("VALUES").get(null);
            assertEquals(originals.size(), values.length);
            for (int i = 0; i < values.length; i++) {
                assertEquals(originals.get(i), values[i], "string #" + i);
            }
        }
    }
}
