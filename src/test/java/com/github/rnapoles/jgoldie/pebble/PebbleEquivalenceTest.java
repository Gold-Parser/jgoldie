package com.github.rnapoles.jgoldie.pebble;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.pebble.PebbleTemplateEngine;
import com.github.rnapoles.jgoldie.template.pebble.PebbleOptions;
import com.github.rnapoles.jgoldie.template.pebble.PebbleTemplateSource;
import com.github.rnapoles.jgoldie.template.pebble.PgtToPebbleConverter;
import com.github.rnapoles.jgoldie.template.pgt.PgtTemplateEngine;
import com.github.rnapoles.jgoldie.template.pgt.GeneratorOptions;
import com.github.rnapoles.jgoldie.template.pgt.ProgramTemplate;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The point of the converter: a {@code .pgt} template and its Pebble conversion, rendered by the real Pebble engine,
 * must produce exactly the same text as the {@code .pgt} generator. Every template that came with the Builder is
 * checked against several grammars.
 */
class PebbleEquivalenceTest {

    private static final List<String> TEMPLATES = List.of(
            "C_-_Kessels_-_Engine_grammar_h", "C_-_Kessels_-_Engine_template_c", "C_-_Constants_Only", "C_-_Defines",
            "C_-_Hounsell_-_All_In_One", "C-Sharp_-_Calitha_Event_Based", "C-Sharp_-_Calitha", "Delphi_-_Constants_Only",
            "Delphi_-_Rai_Engine", "Generic_-_All_Tables", "Generic_-_Constants_Only");
    private static final List<String> GRAMMARS = List.of("calc", "grm", "tmpl", "dlex");

    @Test
    void convertedTemplatesRenderLikeTheOriginals() {
        PgtToPebbleConverter converter = new PgtToPebbleConverter();
        PgtTemplateEngine original = new PgtTemplateEngine(GeneratorOptions.defaults().withLineSeparator("\n"));
        PebbleTemplateEngine pebble = new PebbleTemplateEngine(PebbleOptions.defaults().withLineSeparator("\n"));

        for (String name : TEMPLATES) {
            ProgramTemplate pgt = ProgramTemplate.load(Path.of("templates", name + ".pgt"));
            PebbleTemplateSource converted = PebbleTemplateSource.parse(converter.convert(pgt).text(), name + ".peb");
            for (String grammar : GRAMMARS) {
                Language language = new CgtLanguageLoader().load(Path.of("lang", grammar + ".cgt"));
                assertEquals(original.generate(pgt, language), pebble.generate(converted, language), name + " / " + grammar);
            }
        }
    }

    @Test
    void outputFileVariablesAgreeToo() {
        ProgramTemplate pgt = ProgramTemplate.parse("##PARAMETERS\n%OutputFile%|%OutputFileBase%|%OutputFilePath%|%OutputPath%\n##END-PARAMETERS\n", "t.pgt");
        PebbleTemplateSource converted = PebbleTemplateSource.parse(new PgtToPebbleConverter().convert(pgt).text(), "t.peb");
        Language calc = new CgtLanguageLoader().load(Path.of("lang", "calc.cgt"));
        Path target = Path.of("some", "dir", "Calc.cs");

        assertEquals(new PgtTemplateEngine(GeneratorOptions.defaults().withLineSeparator("\n")).generate(pgt, calc, target),
                new PebbleTemplateEngine(PebbleOptions.defaults().withLineSeparator("\n")).generate(converted, calc, target));
    }
}
