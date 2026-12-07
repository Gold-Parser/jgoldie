package com.github.rnapoles.jgoldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.template.pgt.*;
import org.junit.jupiter.api.Test;

class ProgramTemplateParserTest {

    private static ProgramTemplate parse(String text) {
        return ProgramTemplate.parse(text, "t.pgt");
    }

    private static String error(String text) {
        return assertThrows(TemplateSyntaxException.class, () -> parse(text)).getMessage();
    }

    private static TemplateNode.Block block(ProgramTemplate template, int index) {
        return (TemplateNode.Block) template.nodes().get(index);
    }

    // ---- the real templates ----------------------------------------------------------------------

    private static final List<String> ALL_TEMPLATES = List.of(
            "C_-_Kessels_-_Engine_grammar_h", "C_-_Kessels_-_Engine_template_c", "C_-_Constants_Only", "C_-_Defines",
            "C_-_Hounsell_-_All_In_One", "C-Sharp_-_Calitha_Event_Based", "C-Sharp_-_Calitha", "Delphi_-_Constants_Only",
            "Delphi_-_Rai_Engine", "Generic_-_All_Tables", "Generic_-_Constants_Only");

    @Test
    void everyBundledTemplateParsesWithoutWarnings() {
        for (String name : ALL_TEMPLATES) {
            ProgramTemplate template = Fixtures.loadTemplate(name);
            assertTrue(template.warnings().isEmpty(), name + ": " + template.warnings());
            assertFalse(template.header().templateName().isEmpty(), name);
            assertFalse(template.header().fileExtension().isEmpty(), name);
            assertFalse(template.nodes().isEmpty(), name);
        }
    }

    @Test
    void headersAreReadFromTheRealFiles() {
        TemplateHeader calitha = Fixtures.loadTemplate("C-Sharp_-_Calitha").header();
        assertEquals("C# - Calitha Engine", calitha.templateName());
        assertEquals("C#", calitha.language());
        assertEquals("Calitha GOLD Parser Engine", calitha.engineName());
        assertEquals("Robert van Loenhout", calitha.author());
        assertEquals("cs", calitha.fileExtension());
        assertTrue(calitha.notes().startsWith("This template creates the constants for symbols\nand rules"));

        assertEquals("pas", Fixtures.loadTemplate("Delphi_-_Rai_Engine").header().fileExtension());
        assertEquals("h", Fixtures.loadTemplate("C_-_Kessels_-_Engine_grammar_h").header().fileExtension());
        assertEquals("c", Fixtures.loadTemplate("C_-_Kessels_-_Engine_template_c").header().fileExtension());
    }

    @Test
    void systemVersionIsAnInformativeHeaderField() {
        assertEquals("GOLD 5.0", parse("##SYSTEM-VERSION 'GOLD 5.0'\nx\n").header().systemVersion());
        assertEquals("v2", parse("##system-version   v2   \nx\n").header().systemVersion(), "tags are case-insensitive");
        assertEquals("", parse("x\n").header().systemVersion(), "empty when absent");
        // It describes the template only; it produces no output and has no other effect.
        assertEquals(1, parse("##SYSTEM-VERSION '5'\nx\n").nodes().size());
        assertTrue(parse("##SYSTEM-VERSION '5'\nx\n").warnings().isEmpty());
        assertTrue(error("##SYMBOLS\n##SYSTEM-VERSION '5'\n##END-SYMBOLS\n").contains("template header tag"));
        for (String name : ALL_TEMPLATES) {
            assertEquals("", Fixtures.loadTemplate(name).header().systemVersion(), name + " does not declare one");
        }
    }

    @Test
    void notesKeepBlankLines() {
        String notes = Fixtures.loadTemplate("Delphi_-_Rai_Engine").header().notes();
        assertTrue(notes.contains("by Alexandre Rai\n\nCan load compiled syntax"), notes);
    }

    @Test
    void idSettingsAreCaseInsensitiveAndDefaultToProperCase() {
        assertEquals(IdCase.UPPER, Fixtures.loadTemplate("C-Sharp_-_Calitha").initialSettings().idCase());      // UPPERCASE
        assertEquals(IdCase.PROPER, Fixtures.loadTemplate("Delphi_-_Rai_Engine").initialSettings().idCase());   // Propercase
        assertEquals(IdCase.UPPER, Fixtures.loadTemplate("C_-_Constants_Only").initialSettings().idCase());     // Uppercase
        assertEquals(IdCase.PROPER, Fixtures.loadTemplate("C_-_Kessels_-_Engine_grammar_h").initialSettings().idCase()); // omitted
        assertEquals("PS", Fixtures.loadTemplate("C_-_Defines").initialSettings().symbolPrefix());
        assertEquals(",", Fixtures.loadTemplate("C_-_Kessels_-_Engine_grammar_h").initialSettings().delimiter());
    }

    @Test
    void tagLinesWithTrailingWhitespaceAreRecognised() {
        // Generic - All Tables has "##RULE-SYMBOLS   "; C - Defines has "##END-RULES   " as its last line.
        ProgramTemplate defines = Fixtures.loadTemplate("C_-_Defines");
        TemplateNode last = defines.nodes().get(defines.nodes().size() - 1);
        assertTrue(last instanceof TemplateNode.Block b && b.type() == BlockType.RULES, last.toString());
    }

    @Test
    void legacyEncodedTemplatesKeepTheirNonBreakingSpaces() {
        ProgramTemplate generic = Fixtures.loadTemplate("Generic_-_All_Tables");
        String all = collectText(generic.nodes());
        assertTrue(all.indexOf('\u00A0') >= 0, "the 0xA0 bytes must decode to U+00A0");
        assertEquals(-1, all.indexOf('\uFFFD'), "no replacement characters");
    }

    private static String collectText(List<TemplateNode> nodes) {
        StringBuilder sb = new StringBuilder();
        for (TemplateNode node : nodes) {
            if (node instanceof TemplateNode.Text text) {
                sb.append(text.content()).append('\n');
            } else if (node instanceof TemplateNode.Block block) {
                sb.append(collectText(block.body()));
            }
        }
        return sb.toString();
    }

    @Test
    void theSameTableBlockCanAppearSeveralTimesAndWithOrWithoutItsWrapper() {
        ProgramTemplate kessels = Fixtures.loadTemplate("C_-_Kessels_-_Engine_grammar_h");
        long wrapperTables = kessels.nodes().stream()
                .filter(n -> n instanceof TemplateNode.Block b && b.type() == BlockType.CHAR_SET_TABLE).count();
        long bareCharSets = kessels.nodes().stream()
                .filter(n -> n instanceof TemplateNode.Block b && b.type() == BlockType.CHAR_SETS).count();
        assertTrue(wrapperTables + bareCharSets >= 1);

        ProgramTemplate calitha = Fixtures.loadTemplate("C-Sharp_-_Calitha");
        long symbolBlocks = calitha.nodes().stream()
                .filter(n -> n instanceof TemplateNode.Block b && b.type() == BlockType.SYMBOLS).count();
        assertTrue(symbolBlocks >= 2, "Calitha uses ##SYMBOLS twice");
    }

    @Test
    void aSettingAtTheStartOfABlockConfiguresTheBlockAndProducesNoText() {
        // Calitha writes "##DELIMITER ','" as the first line inside ##SYMBOLS.
        ProgramTemplate calitha = Fixtures.loadTemplate("C-Sharp_-_Calitha");
        TemplateNode.Block symbols = calitha.nodes().stream()
                .filter(n -> n instanceof TemplateNode.Block b && b.type() == BlockType.SYMBOLS)
                .map(n -> (TemplateNode.Block) n).findFirst().orElseThrow();
        assertEquals(1, symbols.settings().size());
        assertEquals(SettingType.DELIMITER, symbols.settings().get(0).type());
        assertEquals(",", symbols.settings().get(0).value());
        assertTrue(symbols.body().stream().noneMatch(n -> n instanceof TemplateNode.Setting));
    }

    // ---- syntax ----------------------------------------------------------------------------------

    @Test
    void parsesBlocksAndKeepsTextOrder() {
        ProgramTemplate t = parse("before\n##SYMBOLS\nbody %ID%\n##END-SYMBOLS\nafter\n");
        assertEquals(3, t.nodes().size());
        assertEquals("before", ((TemplateNode.Text) t.nodes().get(0)).content());
        TemplateNode.Block symbols = block(t, 1);
        assertEquals(BlockType.SYMBOLS, symbols.type());
        assertEquals(2, symbols.line());
        assertEquals("body %ID%", ((TemplateNode.Text) symbols.body().get(0)).content());
        assertEquals("after", ((TemplateNode.Text) t.nodes().get(2)).content());
    }

    @Test
    void tagsAreCaseInsensitiveAndMayBeIndented() {
        ProgramTemplate t = parse("  ##symbols\nx\n\t##End-Symbols\n");
        assertEquals(BlockType.SYMBOLS, block(t, 0).type());
    }

    @Test
    void nestedBlocksAreParsedAsATree() {
        ProgramTemplate t = parse("##RULE-TABLE\n##RULES\n##RULE-SYMBOLS\n%SymbolIndex%\n##END-RULE-SYMBOLS\n##END-RULES\n##END-RULE-TABLE\n");
        TemplateNode.Block rules = (TemplateNode.Block) block(t, 0).body().get(0);
        assertEquals(BlockType.RULES, rules.type());
        assertEquals(BlockType.RULE_SYMBOLS, ((TemplateNode.Block) rules.body().get(0)).type());
    }

    @Test
    void textLinesRememberWhetherTheyEndedWithANewline() {
        ProgramTemplate t = parse("one\ntwo");
        assertTrue(((TemplateNode.Text) t.nodes().get(0)).terminated());
        assertFalse(((TemplateNode.Text) t.nodes().get(1)).terminated());
    }

    @Test
    void anyLineEndingStyleIsAccepted() {
        ProgramTemplate t = parse("a\r\nb\nc\rd\n");
        assertEquals(List.of("a", "b", "c", "d"),
                t.nodes().stream().map(n -> ((TemplateNode.Text) n).content()).toList());
        assertEquals(List.of(1, 2, 3, 4), t.nodes().stream().map(n -> ((TemplateNode.Text) n).line()).toList());
    }

    @Test
    void headerValuesMayBeQuotedOrNot() {
        TemplateHeader h = parse("##TEMPLATE-NAME 'My Template'\n##LANGUAGE Java\n##FILE-EXTENSION '.java'\n##AUTHOR   Me   \n").header();
        assertEquals("My Template", h.templateName());
        assertEquals("Java", h.language());
        assertEquals("java", h.fileExtension(), "a leading dot is dropped");
        assertEquals("Me", h.author());
    }

    @Test
    void anEmptyQuotedValueIsAnEmptyString() {
        assertEquals("", parse("##ID-SEPARATOR ''\nx\n").initialSettings().idSeparator());
        // Matches GOLD's own CleanValue: the text between the quotes is trimmed too, so a delimiter of
        // nothing but whitespace becomes empty, not whitespace.
        assertEquals("", parse("##DELIMITER ' '\nx\n").initialSettings().delimiter());
    }

    @Test
    void singleLineNotesAreAccepted() {
        assertEquals("quick note", parse("##NOTES quick note\ntext\n").header().notes());
    }

    @Test
    void textThatOnlyLooksLikeATagIsKeptAsText() {
        ProgramTemplate t = parse("#define CAT(a,b) a##b\n##define X 1\n##SYMBOLSX\n");
        assertEquals(3, t.nodes().size());
        assertTrue(t.nodes().stream().allMatch(n -> n instanceof TemplateNode.Text));
        assertEquals(2, t.warnings().size(), "the two lines that start with ## are reported");
        assertTrue(t.warnings().get(0).contains("t.pgt(2)"), t.warnings().toString());
    }

    @Test
    void textAfterABlockTagIsIgnoredWithAWarning() {
        ProgramTemplate t = parse("##SYMBOLS junk\nx\n##END-SYMBOLS\n");
        assertEquals(1, t.warnings().size());
        assertEquals(BlockType.SYMBOLS, block(t, 0).type());
    }

    @Test
    void topLevelSettingsStayInPlaceAndBlockSettingsMoveIntoTheBlock() {
        ProgramTemplate t = parse("##DELIMITER ','\n##SYMBOLS\n##DELIMITER ';'\nx\n##END-SYMBOLS\n##DELIMITER '|'\n");
        assertTrue(t.nodes().get(0) instanceof TemplateNode.Setting);
        assertEquals(";", block(t, 1).settings().get(0).value());
        assertEquals(1, block(t, 1).body().size());
        assertTrue(t.nodes().get(2) instanceof TemplateNode.Setting);
        assertEquals(",", t.initialSettings().delimiter(), "only the leading settings are the 'initial' ones");
    }

    // ---- errors ----------------------------------------------------------------------------------

    @Test
    void unclosedBlocksAreReportedAtTheirStart() {
        TemplateSyntaxException e = assertThrows(TemplateSyntaxException.class, () -> parse("a\n##SYMBOLS\nb\n"));
        assertEquals(2, e.line());
        assertTrue(e.getMessage().startsWith("t.pgt(2): ##SYMBOLS block is never closed"), e.getMessage());
    }

    @Test
    void anEndTagWithoutAStartIsAnError() {
        assertTrue(error("x\n##END-RULES\n").contains("t.pgt(2): ##END-RULES without a matching ##RULES"));
    }

    @Test
    void mismatchedEndTagsAreAnErrorNamingBothLines() {
        String message = error("##SYMBOLS\nx\n##END-RULES\n");
        assertTrue(message.contains("t.pgt(3)") && message.contains("opened on line 1"), message);
    }

    @Test
    void blocksMustBeNestedInTheirParents() {
        assertTrue(error("##RULE-SYMBOLS\n##END-RULE-SYMBOLS\n").contains("must be inside"));
        assertTrue(error("##SYMBOLS\n##RULE-SYMBOLS\n##END-RULE-SYMBOLS\n##END-SYMBOLS\n")
                .contains("##RULE-SYMBOLS cannot be used inside ##SYMBOLS"));
        assertTrue(error("##SYMBOL-TABLE\n##RULES\n##END-RULES\n##END-SYMBOL-TABLE\n")
                .contains("##RULES cannot be used inside ##SYMBOL-TABLE"));
        assertTrue(error("##SYMBOLS\n##SYMBOLS\n##END-SYMBOLS\n##END-SYMBOLS\n").contains("cannot be used inside"));
    }

    @Test
    void headerTagsCannotAppearInsideBlocks() {
        assertTrue(error("##SYMBOLS\n##LANGUAGE 'x'\n##END-SYMBOLS\n").contains("template header tag"));
    }

    @Test
    void anUnknownIdCaseSilentlyFallsBackLikeGoldsOwnParserDoes() {
        // GOLD Parser Builder's GetTypeCase never errors on a bad value; it quietly treats it as AsIs.
        // This project's IdCase.parse matches that, so a template with a typo here no longer fails the build
        // (it used to), it just gets the words' original capitalisation instead of the one it asked for.
        ProgramTemplate template = parse("##ID-CASE Shouting\nx\n");
        assertTrue(template.warnings().isEmpty(), template.warnings().toString());
        assertEquals(IdCase.NONE, template.initialSettings().idCase());
    }

    @Test
    void pascalcaseIsAnAcceptedSynonymForPropercase() {
        assertEquals(IdCase.PROPER, parse("##ID-CASE PascalCase\nx\n").initialSettings().idCase());
    }

    @Test
    void propertiesIsAnAcceptedSynonymForParameters() {
        ProgramTemplate t = parse("##PROPERTIES\n%Name%\n##END-PROPERTIES\n");
        assertEquals(BlockType.PARAMETERS, block(t, 0).type());
    }

    @Test
    void productionsAndItsSubBlocksAreAcceptedSynonymsForRules() {
        ProgramTemplate t = parse("##PRODUCTION-TABLE\n##PRODUCTIONS\n##PRODUCTION-SYMBOLS\n%SymbolIndex%\n"
                + "##END-PRODUCTION-SYMBOLS\n##END-PRODUCTIONS\n##END-PRODUCTION-TABLE\n");
        TemplateNode.Block table = block(t, 0);
        assertEquals(BlockType.RULE_TABLE, table.type());
        TemplateNode.Block rules = (TemplateNode.Block) table.body().get(0);
        assertEquals(BlockType.RULES, rules.type());
        assertEquals(BlockType.RULE_SYMBOLS, ((TemplateNode.Block) rules.body().get(0)).type());
    }

    @Test
    void mixingASynonymWithItsCanonicalEndTagIsStillAMismatch() {
        // PRODUCTIONS and RULES are the same block once normalised, so this closes cleanly...
        assertEquals(BlockType.RULES, block(parse("##PRODUCTIONS\nx\n##END-RULES\n"), 0).type());
        // ...but a genuinely different block's end tag still doesn't match.
        assertTrue(error("##PRODUCTIONS\nx\n##END-SYMBOLS\n").contains("does not match"));
    }

    @Test
    void theNewlyRecognisedGlobalSettingsNoLongerLookLikeUnknownTags() {
        ProgramTemplate t = parse("##ID-USE-RULE-BODY 'False'\n##TRUE-VALUE 'Yes'\n##FALSE-VALUE 'No'\n"
                + "##UNSET-VALUE 'n/a'\nx\n");
        assertTrue(t.warnings().isEmpty(), t.warnings().toString());
        RenderSettings settings = t.initialSettings();
        assertFalse(settings.useRuleBodyForIds());
        assertEquals("Yes", settings.trueValue());
        assertEquals("No", settings.falseValue());
        assertEquals("n/a", settings.unsetValue());
    }

    @Test
    void idUseRuleBodyIsTrueUnlessTheValueIsLiterallyFalse() {
        assertTrue(RenderSettings.defaults().useRuleBodyForIds());
        assertTrue(parse("##ID-USE-RULE-BODY 'Whatever'\nx\n").initialSettings().useRuleBodyForIds());
        assertTrue(parse("##ID-USE-RULE-BODY ''\nx\n").initialSettings().useRuleBodyForIds());
        assertFalse(parse("##ID-USE-RULE-BODY 'FALSE'\nx\n").initialSettings().useRuleBodyForIds());
        assertFalse(parse("##ID-USE-RULE-BODY 'false'\nx\n").initialSettings().useRuleBodyForIds());
    }

    @Test
    void notesProblemsAreReported() {
        assertTrue(error("##NOTES\ntext\n").contains("##NOTES block is never closed"));
        assertTrue(error("##END-NOTES\n").contains("without a matching ##NOTES"));
    }

    @Test
    void tagsInsideNotesAreNotInterpreted() {
        ProgramTemplate t = parse("##NOTES\n##SYMBOLS\n##END-NOTES\nx\n");
        assertEquals("##SYMBOLS", t.header().notes());
        assertEquals(1, t.nodes().size());
    }

    // ---- reading files ---------------------------------------------------------------------------

    @Test
    void decodingPrefersUtf8ButFallsBackToWindows1252() {
        assertEquals("caf\u00e9 \u2603", ProgramTemplate.decode("caf\u00e9 \u2603".getBytes(StandardCharsets.UTF_8)));
        assertEquals("caf\u00e9\u00a0", ProgramTemplate.decode(new byte[] {'c', 'a', 'f', (byte) 0xE9, (byte) 0xA0}));
        assertEquals("\u20ac", ProgramTemplate.decode(new byte[] {(byte) 0x80}), "Windows-1252, not ISO-8859-1");
    }

    @Test
    void byteOrderMarksAreHonoured() {
        assertEquals("ab", ProgramTemplate.decode(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'a', 'b'}));
        assertEquals("ab", ProgramTemplate.decode(new byte[] {(byte) 0xFF, (byte) 0xFE, 'a', 0, 'b', 0}));
        assertEquals("ab", ProgramTemplate.decode(new byte[] {(byte) 0xFE, (byte) 0xFF, 0, 'a', 0, 'b'}));
    }

    @Test
    void missingFilesAreReported() {
        assertThrows(GoldieException.class,
                () -> ProgramTemplate.load(java.nio.file.Path.of("templates/nope.pgt")));
    }
}
