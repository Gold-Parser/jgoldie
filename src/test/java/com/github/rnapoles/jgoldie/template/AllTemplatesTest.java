package com.github.rnapoles.jgoldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.model.Language;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.github.rnapoles.jgoldie.template.pgt.PgtTemplateEngine;
import com.github.rnapoles.jgoldie.template.pgt.GeneratorOptions;
import org.junit.jupiter.api.Test;

/** Runs every template that came with the Builder against several real grammars. */
class AllTemplatesTest {

    private static final List<String> TEMPLATES = List.of(
            "C_-_Kessels_-_Engine_grammar_h", "C_-_Kessels_-_Engine_template_c", "C_-_Constants_Only", "C_-_Defines",
            "C_-_Hounsell_-_All_In_One", "C-Sharp_-_Calitha_Event_Based", "C-Sharp_-_Calitha", "Delphi_-_Constants_Only",
            "Delphi_-_Rai_Engine", "Generic_-_All_Tables", "Generic_-_Constants_Only");
    private static final List<String> GRAMMARS = List.of("calc", "grm", "tmpl", "dlex");

    /** Every variable the format defines. */
    private static final Pattern KNOWN_VARIABLE = Pattern.compile("%(about|about\\.xml|author|author\\.xml|casesensitive"
            + "|name|name\\.xml|startsymbol|version|version\\.xml|outputfile|outputfilebase|outputfilepath|outputpath"
            + "|count|initialstate|index|value|value\\.padded|id|id\\.padded|kind|description|description\\.xml"
            + "|delimiter|nonterminalindex|symbolcount|symbolindex|charcount|chars\\.list|chars\\.rangelist"
            + "|chars\\.xml|unicodeindex|acceptindex|edgecount|charsetindex|target|actioncount|action|action\\.name)%",
            Pattern.CASE_INSENSITIVE);

    private static final PgtTemplateEngine GENERATOR = new PgtTemplateEngine(GeneratorOptions.defaults().withLineSeparator("\n"));

    private static String generate(String template, String grammar) {
        return GENERATOR.generate(Fixtures.loadTemplate(template), Fixtures.cgt(grammar));
    }

    @Test
    void everyTemplateExpandsForEveryGrammarWithNothingLeftOver() {
        for (String template : TEMPLATES) {
            for (String grammar : GRAMMARS) {
                String out = generate(template, grammar);
                assertFalse(out.isEmpty(), template + " / " + grammar);
                Matcher leftover = KNOWN_VARIABLE.matcher(out);
                if (leftover.find()) {
                    org.junit.jupiter.api.Assertions.assertTrue(false, template + " / " + grammar + ": unexpanded " + leftover.group());
                }
                assertEquals(-1, out.indexOf('\r'), "line endings are normalised");
                assertEquals(out, generate(template, grammar), "deterministic");
            }
        }
    }

    @Test
    void definesProducesOneConstantPerSymbolAndRule() {
        for (String grammar : GRAMMARS) {
            Language language = Fixtures.cgt(grammar);
            long defines = generate("C_-_Defines", grammar).lines().filter(l -> l.startsWith("#define PS_")).count();
            assertEquals(language.symbols().size() + language.rules().size(), defines, grammar);
        }
    }

    @Test
    void constantsAreNamedForTheirRules() {
        for (String template : List.of("C-Sharp_-_Calitha", "C-Sharp_-_Calitha_Event_Based", "Delphi_-_Constants_Only",
                "C_-_Constants_Only", "Generic_-_Constants_Only")) {
            String out = generate(template, "calc").toLowerCase();
            assertTrue(out.contains("rule_value_lparen_rparen"), template);
            assertTrue(out.contains("symbol_add_exp"), template);
        }
    }

    /**
     * The Kessels templates write the complete tables as C arrays such as {@code int A[3+1] = { ..., -1};}.
     * If counts or delimiters were wrong somewhere, an array's declared size would not match its entries.
     */
    @Test
    void generatedCArraysHaveTheirDeclaredSizes() {
        Pattern array = Pattern.compile("(?:wchar_t|int|struct \\w+)\\s+(\\w+)\\[(\\d+)\\+1\\]\\s*=\\s*\\{\\n(.*?)\\};", Pattern.DOTALL);
        for (String grammar : GRAMMARS) {
            Language language = Fixtures.cgt(grammar);
            Matcher m = array.matcher(generate("C_-_Kessels_-_Engine_grammar_h", grammar));
            int arrays = 0;
            int charSets = 0;
            int dfaEdgeArrays = 0;
            int lalrArrays = 0;
            while (m.find()) {
                arrays++;
                int declared = Integer.parseInt(m.group(2));
                long entries = m.group(3).lines().filter(l -> !l.isBlank()).count();
                assertEquals(declared + 1, entries, grammar + ": " + m.group(1));
                if (m.group(1).startsWith("GrammarCharset")) {
                    charSets++;
                } else if (m.group(1).startsWith("GrammarDfaEdgeArray")) {
                    dfaEdgeArrays++;
                } else if (m.group(1).startsWith("GrammarLalrActionArray")) {
                    lalrArrays++;
                }
            }
            assertEquals(language.charSets().size(), charSets, grammar);
            assertEquals(language.dfaStates().size(), dfaEdgeArrays, grammar);
            assertEquals(language.lalrStates().size(), lalrArrays, grammar);
            assertTrue(arrays > charSets + dfaEdgeArrays + lalrArrays, "rule symbol arrays as well");
        }
    }

    @Test
    void genericAllTablesStatesTheTableSizes() {
        String out = generate("Generic_-_All_Tables", "calc");
        assertTrue(out.contains("Name             : Calc"), out.substring(0, 300));
        List<String> counts = out.lines().filter(l -> l.startsWith("Table Count: ")).map(l -> l.substring(13)).toList();
        // symbols, rules, character sets, DFA states, LALR states
        assertEquals(List.of("14", "10", "8", "9", "19"), counts);
    }

    @Test
    void headerTagsNeverReachTheOutput() {
        for (String template : TEMPLATES) {
            String out = generate(template, "calc");
            assertFalse(out.lines().anyMatch(l -> l.stripLeading().startsWith("##")), template);
        }
    }

    @Test
    void largeGrammarsGenerateInReasonableTime() {
        long start = System.nanoTime();
        String out = generate("Generic_-_All_Tables", "dlex");
        assertTrue(out.length() > 1_000_000);
        assertTrue((System.nanoTime() - start) / 1_000_000 < 20_000, "should take well under 20 seconds");
    }
}
