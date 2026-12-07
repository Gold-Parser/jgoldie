package com.github.rnapoles.jgoldie.pebble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.pebble.PebbleTemplateEngine;
import com.github.rnapoles.jgoldie.template.pebble.PebbleGenerationException;
import com.github.rnapoles.jgoldie.template.pebble.PebbleOptions;
import com.github.rnapoles.jgoldie.template.pebble.PebbleTemplateSource;
import com.github.rnapoles.jgoldie.template.pgt.IdCase;
import com.github.rnapoles.jgoldie.template.pgt.IdentifierGenerator;
import com.github.rnapoles.jgoldie.template.pgt.IdentifierSettings;
import com.github.rnapoles.jgoldie.template.pgt.Identifiers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Renders templates with the real Pebble engine. */
class PebbleEngineTest {
    private final Language calc = new GrammarCompiler().compileFile(Path.of("lang", "calc.grm")).language();
    private final PebbleTemplateEngine generator = new PebbleTemplateEngine(PebbleOptions.defaults().withLineSeparator("\n"));

    private String render(String template) {
        return generator.generate(PebbleTemplateSource.parse(template, "t.peb"), calc);
    }

    @Test
    void rendersVariablesOfTheModel() {
        assertEquals("Calc 0.01 10 false", render("{{ grammar.name }} {{ grammar.version }} {{ grammar.startSymbol }} {{ grammar.caseSensitive }}"));
        assertEquals("<Add Exp> Symbol_Add_Exp", render("{{ symbols[10].description }} {{ symbols[10].id }}"));
    }

    @Test
    void codeIsNotHtmlEscaped() {
        assertEquals("<Add Exp> & \"x\"", render("{{ symbols[10].description }} & \"x\""));
    }

    @Test
    void loopsOverTablesAndSeesTheLoopVariable() {
        assertEquals("EOF;Error;Whitespace;", render("{% for s in symbols %}{% if s.index < 3 %}{{ s.name }};{% endif %}{% endfor %}"));
        assertEquals("0,1,2,3,4,5,6,7,8,9.", render("{% for r in rules %}{{ r.index }}{{ loop.last ? '.' : ',' }}{% endfor %}"));
    }

    @Test
    void ordinaryPebbleTemplatesTrimTheNewlineAfterATag() {
        String out = render("{% for r in rules %}\nconst {{ r.id }} = {{ r.index }};\n{% endfor %}\n");
        String[] lines = out.split("\n");
        assertEquals(10, lines.length, out);
        assertEquals("const Rule_Add_Exp_Plus = 0;", lines[0]);
    }

    // ---- the filters -------------------------------------------------------------------------------

    @Test
    void allSevenFiltersAreAvailable() {
        assertEquals("Add Exp|ADD EXP|add exp|AddExp|addExp|add-exp|ADD-EXP",
                render("{{ 'add exp' | ProperCase }}|{{ 'add exp' | Uppercase }}|{{ 'ADD EXP' | Lowercase }}|"
                        + "{{ 'add exp' | PascalCase }}|{{ 'Add Exp' | CamelCase }}|{{ 'Add Exp' | KebabCase }}|{{ 'add exp' | KebabUpperCase }}"));
    }

    @Test
    void filtersWorkOnModelValuesAndCanBeChained() {
        assertEquals("AddExp addExp add-exp ADD-EXP", render("{{ symbols[10].name | PascalCase }} {{ symbols[10].name | CamelCase }} "
                + "{{ symbols[10].name | KebabCase }} {{ symbols[10].name | KebabUpperCase }}"));
        assertEquals("ADDEXP", render("{{ symbols[10].name | PascalCase | Uppercase }}"));
        assertEquals("Lparen Plus", render("{{ symbols[4].name | PascalCase }} {{ symbols[8].name | PascalCase }}"));
    }

    @Test
    void aListOfWordsIsTreatedAsText() {
        assertEquals("RuleAddExpPlus", render("Rule{{ rules[0].words | PascalCase }}"));
        assertEquals("rule-add-exp-plus", render("rule-{{ rules[0].words | KebabCase }}"));
    }

    // ---- the functions -----------------------------------------------------------------------------

    @Test
    void identifiersFunction() {
        assertEquals("SYMBOL_LPAREN RULE_ADD_EXP_PLUS",
                render("{% set ids = identifiers('Uppercase', '_', 'Symbol', 'Rule') %}{{ ids.symbols[4] }} {{ ids.rules[0] }}"));

        // Padded identifiers are as wide as the longest identifier of their table.
        Identifiers expected = IdentifierGenerator.generate(calc, new IdentifierSettings(IdCase.LOWER, ".", "S", "r"));
        String padded = expected.symbols().get(0) + " ".repeat(expected.longestSymbol() - expected.symbols().get(0).length());
        assertEquals("s.eof", expected.symbols().get(0));
        assertEquals(padded + "|r.add.exp.plus",
                render("{% set ids = identifiers('Lowercase', '.', 'S', 'r') %}{{ ids.symbolsPadded[0] }}|{{ ids.rules[0] }}"));
    }

    @Test
    void rangeListFunction() {
        assertEquals("9..13, 32, 160", render("{{ rangeList(0, '..', ',') }}"));
        assertEquals("9-13; 32; 160", render("{{ rangeList(0, '-', ';') }}"));
    }

    @Test
    void functionErrorsAreReported() {
        // an unknown case name is not an error (GOLD silently treats it as "as is"), a missing argument is
        assertEquals("", render("{% set ids = identifiers('Shouting', '_', 'S', 'R') %}"));
        assertThrows(PebbleGenerationException.class, () -> render("{{ identifiers('Uppercase', '_', 'S') }}"));
        assertThrows(PebbleGenerationException.class, () -> render("{{ rangeList('x', '..', ',') }}"));
    }

    // ---- options and errors ------------------------------------------------------------------------

    @Test
    void identifierSettingsOfTheOptionsDecideTheIdsInTheModel() {
        PebbleTemplateEngine upper = new PebbleTemplateEngine(PebbleOptions.defaults().withLineSeparator("\n")
                .withIdentifiers(new IdentifierSettings(IdCase.UPPER, "_", "SYM", "R")));
        assertEquals("SYM_LPAREN R_ADD_EXP_PLUS",
                upper.generate(PebbleTemplateSource.parse("{{ symbols[4].id }} {{ rules[0].id }}", "t"), calc));
    }

    @Test
    void unknownVariablesFailUnlessLenient() {
        PebbleTemplateSource template = PebbleTemplateSource.parse("a{{ nothing.here }}b", "typo.peb");
        PebbleGenerationException e = assertThrows(PebbleGenerationException.class, () -> generator.generate(template, calc));
        assertTrue(e.getMessage().contains("typo.peb"), e.getMessage());

        PebbleTemplateEngine lenient = new PebbleTemplateEngine(PebbleOptions.defaults().withLineSeparator("\n").withStrictVariables(false));
        assertEquals("ab", lenient.generate(template, calc));
    }

    @Test
    void syntaxErrorsNameTheTemplate() {
        PebbleGenerationException e = assertThrows(PebbleGenerationException.class, () -> render("{% for x in %}"));
        assertTrue(e.getMessage().startsWith("Pebble template 't.peb': "), e.getMessage());
    }

    @Test
    void lineEndingsAreReplacedByTheChosenSeparator() {
        PebbleTemplateSource template = PebbleTemplateSource.parse("a\r\nb\nc\rd", "t");
        assertEquals("a|b|c|d", new PebbleTemplateEngine(PebbleOptions.defaults().withLineSeparator("|")).generate(template, calc));
        assertEquals("a\r\nb\r\nc\r\nd", new PebbleTemplateEngine(PebbleOptions.defaults().withLineSeparator("\r\n")).generate(template, calc));
    }

    @Test
    void descriptiveDirectivesAreNotPartOfTheOutput() {
        assertEquals("Calc", render("{# @language: Java #}\n{{ grammar.name }}"));
    }

    @Test
    void outputVariablesFollowTheTargetPath() {
        PebbleTemplateSource template = PebbleTemplateSource.parse("{{ output.file }}|{{ output.fileBase }}", "t");
        assertEquals("Calc.cs|Calc", generator.generate(template, calc, Path.of("x", "Calc.cs")));
        assertEquals("|", generator.generate(template, calc));
    }

    @Test
    void generateToFileWritesWithTheChosenEncoding() throws Exception {
        Path dir = Files.createTempDirectory("goldie-pebble");
        try {
            Path target = dir.resolve("deep").resolve("Out.txt");
            PebbleTemplateSource template = PebbleTemplateSource.parse("caf\u00e9 {{ output.file }}!\n", "t");
            new PebbleTemplateEngine(PebbleOptions.defaults().withLineSeparator("\n")).generateToFile(template, calc, target);
            assertEquals("caf\u00e9 Out.txt!\n", Files.readString(target, StandardCharsets.UTF_8));

            new PebbleTemplateEngine(PebbleOptions.defaults().withLineSeparator("\n").withCharset(StandardCharsets.ISO_8859_1))
                    .generateToFile(template, calc, target);
            assertEquals((byte) 0xE9, Files.readAllBytes(target)[3]);
        } finally {
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }
}
