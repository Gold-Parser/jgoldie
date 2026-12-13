package com.github.rnapoles.jgoldie.pebble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.template.pebble.PebbleConversion;
import com.github.rnapoles.jgoldie.template.pebble.PebbleTemplateSource;
import com.github.rnapoles.jgoldie.template.pebble.PgtToPebbleConverter;
import com.github.rnapoles.jgoldie.template.pebble.TemplateConversionException;
import com.github.rnapoles.jgoldie.template.pgt.ProgramTemplate;
import com.github.rnapoles.jgoldie.template.pgt.TemplateHeader;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class PgtToPebbleConverterTest {

    private static final List<String> SHIPPED = List.of(
            "C_-_Kessels_-_Engine_grammar_h", "C_-_Kessels_-_Engine_template_c", "C_-_Constants_Only", "C_-_Defines",
            "C_-_Hounsell_-_All_In_One", "C-Sharp_-_Calitha_Event_Based", "C-Sharp_-_Calitha", "Delphi_-_Constants_Only",
            "Delphi_-_Rai_Engine", "Generic_-_All_Tables", "Generic_-_Constants_Only");

    /** The whole converted text, with the directives that every conversion carries. */
    private static String convertWithSettings(String pgt) {
        return new PgtToPebbleConverter().convert(ProgramTemplate.parse(pgt, "dir/t.pgt")).text();
    }

    /** The converted text without the identifier-setting and origin directives, which are tested on their own. */
    private static String convert(String pgt) {
        return convertWithSettings(pgt).replaceAll(
                "(?m)^\\{# @(id-case|id-separator|symbol-prefix|rule-prefix|converted-from): .*#\\}\\n", "");
    }

    // ---- structure ---------------------------------------------------------------------------------

    @Test
    void blocksBecomeForLoopsGluedToTheirText() {
        assertEquals("a\n{% for symbol in symbols %}{{ symbol.name }}{{ \"\n\" }}{% endfor %}b\n",
                convert("a\n##SYMBOLS\n%Name%\n##END-SYMBOLS\nb\n"));
    }

    @Test
    void everyBlockTypeHasItsLoop() {
        assertEquals("{% for rule in rules %}{% for ruleSymbol in rule.symbolIndices %}{{ ruleSymbol }}{{ \"\n\" }}{% endfor %}{% endfor %}",
                convert("##RULES\n##RULE-SYMBOLS\n%SymbolIndex%\n##END-RULE-SYMBOLS\n##END-RULES\n"));
        assertEquals("{% for charSet in charSets %}{% for codePoint in charSet.chars %}{{ codePoint }}{{ \"\n\" }}{% endfor %}{% endfor %}",
                convert("##CHAR-SETS\n##CHARS\n%UnicodeIndex%\n##END-CHARS\n##END-CHAR-SETS\n"));
        assertEquals("{% for dfaState in dfa.states %}{% for dfaEdge in dfaState.edges %}{{ dfaEdge.target }}{{ \"\n\" }}{% endfor %}{% endfor %}",
                convert("##DFA-STATES\n##DFA-EDGES\n%Target%\n##END-DFA-EDGES\n##END-DFA-STATES\n"));
        assertEquals("{% for lalrState in lalr.states %}{% for lalrAction in lalrState.actions %}{{ lalrAction.actionName }}{{ \"\n\" }}{% endfor %}{% endfor %}",
                convert("##LALR-STATES\n##LALR-ACTIONS\n%Action.Name%\n##END-LALR-ACTIONS\n##END-LALR-STATES\n"));
    }

    @Test
    void tableWrappersAndParametersAddNoTags() {
        assertEquals("{{ symbols | length }}{{ \"\n\" }}", convert("##SYMBOL-TABLE\n%Count%\n##END-SYMBOL-TABLE\n"));
        assertEquals("{{ dfa.states | length }} {{ dfa.initialState }}{{ \"\n\" }}",
                convert("##DFA-TABLE\n%Count% %InitialState%\n##END-DFA-TABLE\n"));
        assertEquals("{{ grammar.name }} {{ grammar.caseSensitive ? 'True' : 'False' }} {{ grammar.startSymbol }}{{ \"\n\" }}",
                convert("##PARAMETERS\n%Name% %CaseSensitive% %StartSymbol%\n##END-PARAMETERS\n"));
    }

    @Test
    void innerVariablesCanUseTheTableVariablesOfALoopWithoutItsWrapper() {
        assertEquals("{% for symbol in symbols %}{{ symbols | length }}{{ \"\n\" }}{% endfor %}", convert("##SYMBOLS\n%Count%\n##END-SYMBOLS\n"));
    }

    @Test
    void variablesResolveToTheInnermostBlockThatDefinesThem() {
        // %Value% is the rule number in RULES but the action's target in LALR-ACTIONS.
        assertEquals("{% for rule in rules %}{{ rule.index }}{{ \"\n\" }}{% endfor %}"
                        + "{% for lalrState in lalr.states %}{% for lalrAction in lalrState.actions %}{{ lalrAction.value }}|{{ lalrState.index }}{{ \"\n\" }}{% endfor %}{% endfor %}",
                convert("##RULES\n%Value%\n##END-RULES\n##LALR-STATES\n##LALR-ACTIONS\n%Value%|%Index%\n##END-LALR-ACTIONS\n##END-LALR-STATES\n"));
    }

    // ---- delimiters --------------------------------------------------------------------------------

    @Test
    void theDelimiterIsBlankedAfterTheLastItem() {
        assertEquals("{% for rule in rules %}{{ rule.index }}{{ loop.last ? ' ' : ',' }}{{ \"\n\" }}{% endfor %}",
                convert("##DELIMITER ','\n##RULES\n%Index%%Delimiter%\n##END-RULES\n"));
        assertEquals("{% for rule in rules %}{{ loop.last ? '  ' : ';;' }}{{ \"\n\" }}{% endfor %}",
                convert("##RULES\n##DELIMITER ';;'\n%Delimiter%\n##END-RULES\n"));
    }

    @Test
    void anEmptyDelimiterProducesNothing() {
        assertEquals("{% for rule in rules %}{{ rule.index }}|\n{% endfor %}", convert("##RULES\n%Index%%Delimiter%|\n##END-RULES\n"));
    }

    @Test
    void delimitersAreChosenForTheLoopTheyAreUsedIn() {
        String text = convert("##DELIMITER ','\n##RULES\n##RULE-SYMBOLS\n%Delimiter%\n##END-RULE-SYMBOLS\n%Delimiter%\n##END-RULES\n");
        assertEquals("{% for rule in rules %}{% for ruleSymbol in rule.symbolIndices %}{{ loop.last ? ' ' : ',' }}{{ \"\n\" }}{% endfor %}"
                + "{{ loop.last ? ' ' : ',' }}{{ \"\n\" }}{% endfor %}", text);
    }

    @Test
    void settingsAtTheTopApplyFromThereOn() {
        // No delimiter yet in the first block, so %Delimiter% is empty there; ';' from the second block on.
        assertEquals("{% for rule in rules %}{{ \"\n\" }}{% endfor %}"
                        + "{% for rule in rules %}{{ loop.last ? ' ' : ';' }}{{ \"\n\" }}{% endfor %}",
                convert("##RULES\n%Delimiter%\n##END-RULES\n##DELIMITER ';'\n##RULES\n%Delimiter%\n##END-RULES\n"));
    }

    @Test
    void quotesInDelimitersAreHandledAndTheImpossibleIsReported() {
        assertTrue(convert("##DELIMITER '\"'\n##RULES\n%Delimiter%\n##END-RULES\n").contains("loop.last ? ' ' : '\"'"));
        assertTrue(convert("##DELIMITER '''\n##RULES\n%Delimiter%\n##END-RULES\n").contains("loop.last ? ' ' : \"'\""));

        TemplateConversionException backslash = assertThrows(TemplateConversionException.class,
                () -> convert("##DELIMITER '\\'\n##RULES\n%Delimiter%\n##END-RULES\n"));
        assertTrue(backslash.getMessage().contains("backslash"), backslash.getMessage());
        assertThrows(TemplateConversionException.class, () -> convert("##DELIMITER '\"''\n##RULES\n%Delimiter%\n##END-RULES\n"));
    }

    @Test
    void anUnrepresentableSettingOnlyMattersWhereItIsUsed() {
        // The backslash delimiter would be needed for %Chars.List% but this block never uses it.
        assertEquals("{% for charSet in charSets %}{{ charSet.index }}{{ \"\n\" }}{% endfor %}",
                convert("##DELIMITER '\\'\n##CHAR-SETS\n%Index%\n##END-CHAR-SETS\n"));
    }

    // ---- identifiers -------------------------------------------------------------------------------

    @Test
    void identifiersUseTheFunctionWithTheSettingsInEffect() {
        assertEquals("{% set ids = identifiers('Uppercase', '_', 'Symbol', 'Rule') %}"
                        + "{% for symbol in symbols %}{{ ids.symbols[symbol.index] }}|{{ ids.symbolsPadded[symbol.index] }}{{ \"\n\" }}{% endfor %}",
                convert("##ID-CASE UPPERCASE\n##SYMBOLS\n%ID%|%ID.Padded%\n##END-SYMBOLS\n"));
        assertEquals("{% set ids = identifiers('ProperCase', '_', 'Symbol', 'Rule') %}"
                        + "{% for rule in rules %}{{ ids.rules[rule.index] }}|{{ ids.rulesPadded[rule.index] }}{{ \"\n\" }}{% endfor %}",
                convert("##RULES\n%ID%|%ID.Padded%\n##END-RULES\n"));
    }

    @Test
    void eachDistinctSetOfSettingsGetsItsOwnVariable() {
        String text = convert("##SYMBOLS\n%ID%\n##END-SYMBOLS\n##SYMBOLS\n##ID-CASE None\n##ID-SEPARATOR ''\n%ID%\n##END-SYMBOLS\n##RULES\n%ID%\n##END-RULES\n");
        assertTrue(text.startsWith("{% set ids = identifiers('ProperCase', '_', 'Symbol', 'Rule') %}"
                + "{% set ids2 = identifiers('None', '', 'Symbol', 'Rule') %}{% for symbol in symbols %}"), text);
        assertTrue(text.contains("{{ ids2.symbols[symbol.index] }}"), text);
        assertTrue(text.endsWith("{% for rule in rules %}{{ ids.rules[rule.index] }}{{ \"\n\" }}{% endfor %}"), text);
    }

    @Test
    void noIdentifierFunctionIsCalledUnlessIdsAreUsed() {
        assertFalse(convert("##SYMBOLS\n%Index%\n##END-SYMBOLS\n").contains("identifiers("));
    }

    @Test
    void charSetListsUseTheDelimiterAndRangeSeparator() {
        assertEquals("{% for charSet in charSets %}{{ charSet.chars | join(', ') }}|{{ rangeList(charSet.index, '-', ',') }}|{{ charSet.xml }}{{ \"\n\" }}{% endfor %}",
                convert("##DELIMITER ','\n##RANGE-CHARS '-'\n##CHAR-SETS\n%Chars.List%|%Chars.RangeList%|%Chars.XML%\n##END-CHAR-SETS\n"));
    }

    // ---- text -------------------------------------------------------------------------------------

    @Test
    void literalPercentSignsAndUnknownVariablesStayAsTheyAre() {
        assertEquals("printf(\"%s %d%\", %Nope%);\n%Index% 100%\n",
                convert("printf(\"%s %d%%\", %Nope%);\n%Index% 100%\n"));
        assertEquals("100%\n", convert("100%%\n"));
        assertEquals("{% for rule in rules %}%Nope% {{ rule.index }}{{ \"\n\" }}{% endfor %}",
                convert("##RULES\n%Nope% %Index%\n##END-RULES\n"));
    }

    @Test
    void literalPebbleDelimitersInTheTextAreEscaped() {
        assertEquals("{{ '{' }}{1}\n", convert("{{1}\n"));
        assertEquals("{{ '{' }}%d} {{ '{' }}#x}\n", convert("{%d} {#x}\n"));
        assertEquals("a {{ '{' }}{{ '{' }}{\n", convert("a {{{\n"));
        assertEquals("int a[2][2] = {{ '{' }}{1,2},{3,4}};\n", convert("int a[2][2] = {{1,2},{3,4}};\n"));
        assertEquals("}} %} #}\n", convert("}} %} #}\n"));
    }

    @Test
    void aBraceNextToAVariableIsNotMistakenForADelimiter() {
        assertEquals("{% for rule in rules %}{{ '{' }}{{ rule.index }}}\n{% endfor %}", convert("##RULES\n{%Index%}\n##END-RULES\n"));
        assertEquals("{% for rule in rules %}r{{ '{' }}{{ rule.index }}={{ '{' }}{{ rule.index }}{{ '{' }}{\n{% endfor %}",
                convert("##RULES\nr{%Index%={%Index%{{\n##END-RULES\n"));
        // Only a brace that could start "{{", "{%" or "{#" is escaped; the last one here is followed by a line break.
        // %Delimiter% is empty here, so the two braces around it meet and must still be escaped.
        assertEquals("{% for rule in rules %}{{ '{' }}{\n{% endfor %}", convert("##RULES\n{%Delimiter%{\n##END-RULES\n"));
    }

    @Test
    void aTagIsNeverFollowedByALineBreak() {
        // Pebble drops the first newline after a tag or expression, so each such newline is written as an expression.
        assertEquals("{% for symbol in symbols %}{{ \"\n\" }}x\n\n{% endfor %}{{ \"\n\" }}y\n",
                convert("##SYMBOLS\n\nx\n\n##END-SYMBOLS\n\ny\n"));
        assertEquals("{% set ids = identifiers('ProperCase', '_', 'Symbol', 'Rule') %}{{ \"\n\" }}"
                        + "{% for symbol in symbols %}{{ ids.symbols[symbol.index] }}{{ \"\n\" }}{% endfor %}",
                convert("\n##SYMBOLS\n%ID%\n##END-SYMBOLS\n"));
    }

    @Test
    void aMissingFinalNewlineIsKept() {
        assertEquals("a\nb", convert("a\nb"));
        assertEquals("{{ symbols | length }}{{ \"\n\" }}", convert("##SYMBOL-TABLE\n%Count%\n##END-SYMBOL-TABLE"));
    }

    @Test
    void lineEndingsInTheTemplateBecomeLineFeeds() {
        assertEquals("a\nb\nc\n", convert("a\r\nb\rc\n"));
    }

    // ---- header and warnings -----------------------------------------------------------------------

    @Test
    void descriptiveFieldsBecomeDirectives() {
        String text = convert("##TEMPLATE-NAME 'My Template'\n##LANGUAGE 'Java'\n##ENGINE-NAME 'Eng'\n##SYSTEM-VERSION '5.0'\n"
                + "##AUTHOR 'Me'\n##FILE-EXTENSION 'java'\n##NOTES\nline one\n\nline three\n##END-NOTES\nbody\n");
        assertEquals("{# @template-name: My Template #}\n{# @language: Java #}\n{# @engine-name: Eng #}\n"
                + "{# @system-version: 5.0 #}\n{# @author: Me #}\n{# @file-extension: java #}\n"
                + "{# @notes: line one #}\n{# @notes:  #}\n{# @notes: line three #}\nbody\n", text);

        PebbleTemplateSource back = PebbleTemplateSource.parse(text, "t.peb");
        assertEquals("body\n", back.text());
        assertEquals("5.0", back.info().systemVersion());
        assertEquals("line one\n\nline three", back.info().notes());
    }

    @Test
    void aTemplateWithoutDescriptionHasOnlyTheSettingAndOriginDirectives() {
        assertEquals("{# @id-case: PROPER #}\n{# @id-separator: _ #}\n{# @symbol-prefix: Symbol #}\n"
                + "{# @rule-prefix: Rule #}\n{# @converted-from: t.pgt #}\nx\n", convertWithSettings("x\n"));
        assertEquals("x\n", convert("x\n"));
    }

    @Test
    void identifierSettingsAndOriginBecomeDirectives() {
        String text = convertWithSettings("##ID-CASE UPPERCASE\n##ID-SEPARATOR '-'\n##ID-SYMBOL-PREFIX 'SYM'\n"
                + "##ID-RULE-PREFIX 'PROD'\nx\n");
        assertTrue(text.startsWith("{# @id-case: UPPER #}\n{# @id-separator: - #}\n{# @symbol-prefix: SYM #}\n"
                + "{# @rule-prefix: PROD #}\n{# @converted-from: t.pgt #}\n"), text);
        assertEquals("x\n", PebbleTemplateSource.parse(text, "t.peb").text());
    }

    @Test
    void warningsOfTheOriginalTemplateAreCarriedOver() {
        PebbleConversion conversion = new PgtToPebbleConverter().convert(ProgramTemplate.parse("##define X\nok\n", "t.pgt"));
        assertEquals(1, conversion.warnings().size());
        assertTrue(conversion.warnings().get(0).contains("'##define X' is not a known tag"));
    }

    // ---- the real templates ------------------------------------------------------------------------

    @Test
    void everyShippedTemplateConvertsAndKeepsItsDescription() {
        for (String name : SHIPPED) {
            ProgramTemplate pgt = ProgramTemplate.load(Path.of("templates", name + ".pgt"));
            PebbleConversion conversion = new PgtToPebbleConverter().convert(pgt);
            assertFalse(conversion.text().contains("{{{"), name + ": an unescaped brace meets a delimiter");
            assertTrue(conversion.text().startsWith("{# @template-name: "), name);

            TemplateHeader original = pgt.header();
            TemplateHeader back = PebbleTemplateSource.parse(conversion.text(), name).info();
            assertEquals(original.templateName(), back.templateName(), name);
            assertEquals(original.language(), back.language(), name);
            assertEquals(original.engineName(), back.engineName(), name);
            assertEquals(original.author(), back.author(), name);
            assertEquals(original.fileExtension(), back.fileExtension(), name);
            assertEquals(original.notes().lines().map(String::stripTrailing).toList(),
                    back.notes().lines().map(String::stripTrailing).toList(), name + " notes");
        }
    }

    @Test
    void conversionIsDeterministic() {
        ProgramTemplate pgt = ProgramTemplate.load(Path.of("templates", "C_-_Kessels_-_Engine_grammar_h.pgt"));
        PgtToPebbleConverter converter = new PgtToPebbleConverter();
        assertEquals(converter.convert(pgt).text(), converter.convert(pgt).text());
    }
}
