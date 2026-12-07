package com.github.rnapoles.jgoldie.pebble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.template.pebble.PebbleTemplateSource;
import com.github.rnapoles.jgoldie.template.pgt.TemplateHeader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class PebbleTemplateSourceTest {

    @Test
    void leadingDirectivesBecomeTheInfoAndAreRemovedFromTheText() {
        PebbleTemplateSource source = PebbleTemplateSource.parse(String.join("\n",
                "{# @template-name: C# - Calitha Engine #}",
                "{# @language: C# #}",
                "{#@engine-name:Calitha GOLD Parser Engine#}",
                "{# @system-version: 5.0 #}",
                "{# @author: Robert van Loenhout #}",
                "{# @file-extension: .cs #}",
                "{# @notes: first line #}",
                "{# @notes:  #}",
                "{# @notes: third line #}",
                "{% for s in symbols %}{{ s.name }}{% endfor %}",
                ""), "t.peb");

        TemplateHeader info = source.info();
        assertEquals("C# - Calitha Engine", info.templateName());
        assertEquals("C#", info.language());
        assertEquals("Calitha GOLD Parser Engine", info.engineName());
        assertEquals("5.0", info.systemVersion());
        assertEquals("Robert van Loenhout", info.author());
        assertEquals("cs", info.fileExtension(), "a leading dot is dropped");
        assertEquals("first line\n\nthird line", info.notes());
        assertEquals("{% for s in symbols %}{{ s.name }}{% endfor %}\n", source.text());
        assertTrue(source.warnings().isEmpty());
    }

    @Test
    void aTemplateWithoutDirectivesIsLeftAlone() {
        String text = "{{ grammar.name }}\n{# an ordinary comment #}\n";
        PebbleTemplateSource source = PebbleTemplateSource.parse(text, "t.peb");
        assertEquals(text, source.text());
        assertEquals(TemplateHeader.empty(), source.info());
    }

    @Test
    void onlyDirectivesAtTheVeryStartCount() {
        PebbleTemplateSource source = PebbleTemplateSource.parse(
                "{# @language: Java #}\n\n{# @author: nobody #}\ntext\n", "t.peb");
        assertEquals("Java", source.info().language());
        assertEquals("", source.info().author(), "a blank line ends the directives");
        assertEquals("\n{# @author: nobody #}\ntext\n", source.text());
    }

    @Test
    void anyLineEndingIsAccepted() {
        assertEquals("x", PebbleTemplateSource.parse("{# @language: A #}\r\n{# @author: B #}\r\nx", "t").text());
        assertEquals("x", PebbleTemplateSource.parse("{# @language: A #}\r{# @author: B #}\rx", "t").text());
        assertEquals("B", PebbleTemplateSource.parse("{# @language: A #}\r\n{# @author: B #}\r\nx", "t").info().author());
    }

    @Test
    void unknownDirectivesAreIgnoredWithAWarning() {
        PebbleTemplateSource source = PebbleTemplateSource.parse("{# @flavour: mint #}\n{# @language: Java #}\nx", "t.peb");
        assertEquals("x", source.text());
        assertEquals("Java", source.info().language());
        assertEquals(1, source.warnings().size());
        assertTrue(source.warnings().get(0).startsWith("t.peb(1): unknown directive '@flavour'"), source.warnings().toString());
    }

    @Test
    void directiveNamesAreCaseInsensitive() {
        assertEquals("Java", PebbleTemplateSource.parse("{# @LANGUAGE: Java #}\nx", "t").info().language());
    }

    @Test
    void emptyInputIsFine() {
        PebbleTemplateSource source = PebbleTemplateSource.parse("", "t");
        assertEquals("", source.text());
        assertEquals(TemplateHeader.empty(), source.info());
    }

    @Test
    void filesAreReadAsUtf8WithOrWithoutABomOrAsWindows1252() throws Exception {
        Path file = Files.createTempFile("goldie", ".peb");
        try {
            Files.write(file, "{# @author: Jos\u00e9 #}\n\u2603".getBytes(StandardCharsets.UTF_8));
            assertEquals("Jos\u00e9", PebbleTemplateSource.load(file).info().author());
            assertEquals("\u2603", PebbleTemplateSource.load(file).text());

            Files.write(file, new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'x'});
            assertEquals("x", PebbleTemplateSource.load(file).text());

            Files.write(file, new byte[] {'c', 'a', 'f', (byte) 0xE9});
            assertEquals("caf\u00e9", PebbleTemplateSource.load(file).text());
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void missingFilesAreReported() {
        assertThrows(GoldieException.class, () -> PebbleTemplateSource.load(Path.of("no/such/template.peb")));
    }
}
