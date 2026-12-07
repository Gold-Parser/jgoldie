package com.github.rnapoles.jgoldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolDescriptions;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.github.rnapoles.jgoldie.template.pgt.IdentifierGenerator;
import org.junit.jupiter.api.Test;

class IdentifierGeneratorTest {

    /** Description to identifier, for every symbol or rule of the expansion of {@code ##X ... ##END-X}. */
    private static Map<String, String> idsByDescription(String block, String endBlock, Language language,
                                                        String settings) {
        String out = Fixtures.expand(settings + "##" + block + "\n%Description%\t%ID%\n##END-" + endBlock + "\n", language);
        Map<String, String> map = new LinkedHashMap<>();
        for (String line : out.split("\n")) {
            String[] parts = line.split("\t");
            map.put(parts[0], parts[1]);
        }
        return map;
    }

    private static final String UPPER = "##ID-CASE UPPERCASE\n##ID-SEPARATOR '_'\n##ID-SYMBOL-PREFIX 'Symbol'\n##ID-RULE-PREFIX 'Rule'\n";

    @Test
    void camelCaseLowersOnlyTheFirstWordIncludingThePrefix() {
        String camel = "##ID-CASE CAMELCASE\n##ID-SEPARATOR ''\n##ID-SYMBOL-PREFIX 'Symbol'\n##ID-RULE-PREFIX 'Rule'\n";
        Map<String, String> ids = idsByDescription("SYMBOLS", "SYMBOLS", Fixtures.simple(), camel);
        assertEquals("symbolMinus", ids.get("'-'"));
        assertEquals("symbolEof", ids.get("(EOF)"));
        String noPrefix = "##ID-CASE CAMELCASE\n##ID-SEPARATOR ''\n##ID-SYMBOL-PREFIX ''\n";
        assertEquals("minus", idsByDescription("SYMBOLS", "SYMBOLS", Fixtures.simple(), noPrefix).get("'-'"));
        assertEquals("addExp", idsByDescription("SYMBOLS", "SYMBOLS", Fixtures.calc(), noPrefix).get("<Add Exp>"));
    }

    @Test
    void ruleBodyTerminalsCanBeLeftOutOfRuleIdentifiers() {
        String with = UPPER;
        String without = UPPER + "##ID-USE-RULE-BODY False\n";
        Map<String, String> a = idsByDescription("RULES", "RULES", Fixtures.calc(), with);
        Map<String, String> b = idsByDescription("RULES", "RULES", Fixtures.calc(), without);
        assertEquals("RULE_ADD_EXP_PLUS", a.get("<Add Exp> ::= <Add Exp> '+' <Mult Exp>"));
        assertEquals("RULE_ADD_EXP", b.get("<Add Exp> ::= <Add Exp> '+' <Mult Exp>"));
        assertEquals("RULE_ADD_EXP2", b.get("<Add Exp> ::= <Add Exp> '-' <Mult Exp>"), "clashes still get a number");
        assertEquals("RULE_VALUE", b.get("<Value> ::= Number"));
    }

    @Test
    void symbolsFollowTheFormatDescriptionsExamples() {
        Map<String, String> ids = idsByDescription("SYMBOLS", "SYMBOLS", Fixtures.simple(), UPPER);
        assertEquals("SYMBOL_EOF", ids.get("(EOF)"));
        assertEquals("SYMBOL_ERROR", ids.get("(Error)"));
        assertEquals("SYMBOL_WHITESPACE", ids.get("(Whitespace)"));
        assertEquals("SYMBOL_MINUS", ids.get("'-'"));
        assertEquals("SYMBOL_PLUS", ids.get("'+'"));
        assertEquals("SYMBOL_END", ids.get("end"));
        assertEquals("SYMBOL_ID", ids.get("Id"));
        assertEquals("SYMBOL_IF", ids.get("if"));
        assertEquals("SYMBOL_READ", ids.get("Read"));
        assertEquals("SYMBOL_THEN", ids.get("then"));
        assertEquals("SYMBOL_WRITE", ids.get("Write"));
        assertEquals("SYMBOL_EXP", ids.get("<Exp>"));
        assertEquals("SYMBOL_STM", ids.get("<Stm>"));
        assertEquals("SYMBOL_STMS", ids.get("<Stms>"));
    }

    @Test
    void rulesFollowTheFormatDescriptionsExamples() {
        Map<String, String> ids = idsByDescription("RULES", "RULES", Fixtures.simple(), UPPER);
        assertEquals("RULE_STMS", ids.get("<Stms> ::= <Stm> <Stms>"));
        assertEquals("RULE_STMS2", ids.get("<Stms> ::= <Stm>"));
        assertEquals("RULE_STM_IF_THEN_END", ids.get("<Stm> ::= if <Exp> then <Stms> end"));
        assertEquals("RULE_STM_READ_ID", ids.get("<Stm> ::= Read Id"));
        assertEquals("RULE_STM_WRITE", ids.get("<Stm> ::= Write <Exp>"));
        assertEquals("RULE_EXP_ID_PLUS", ids.get("<Exp> ::= Id '+' <Exp>"));
        assertEquals("RULE_EXP_ID_MINUS", ids.get("<Exp> ::= Id '-' <Exp>"));
        assertEquals("RULE_EXP_ID", ids.get("<Exp> ::= Id"));
    }

    @Test
    void descriptionsQuoteTerminalsOnlyWhenNeeded() {
        Map<String, String> ids = idsByDescription("SYMBOLS", "SYMBOLS", Fixtures.simple(), UPPER);
        assertTrue(ids.containsKey("end") && ids.containsKey("'+'") && ids.containsKey("<Stms>"), ids.keySet().toString());
    }

    @Test
    void caseSeparatorAndPrefixSettingsAreHonoured() {
        var calc = Fixtures.calc();
        Map<String, String> proper = idsByDescription("SYMBOLS", "SYMBOLS", calc, "##ID-CASE ProperCase\n##ID-SEPARATOR '_'\n##ID-SYMBOL-PREFIX 'Symbol'\n");
        assertEquals("Symbol_Eof", proper.get("(EOF)"));
        assertEquals("Symbol_Add_Exp", proper.get("<Add Exp>"));
        assertEquals("Symbol_Minus", proper.get("'-'"));

        Map<String, String> lower = idsByDescription("SYMBOLS", "SYMBOLS", calc, "##ID-CASE lowercase\n##ID-SEPARATOR '.'\n##ID-SYMBOL-PREFIX 'Sym'\n");
        assertEquals("sym.add.exp", lower.get("<Add Exp>"));

        Map<String, String> none = idsByDescription("SYMBOLS", "SYMBOLS", calc, "##ID-CASE None\n##ID-SEPARATOR ''\n##ID-SYMBOL-PREFIX 'Sym'\n");
        assertEquals("SymAddExp", none.get("<Add Exp>"));
        assertEquals("SymNumber", none.get("Number"));
        assertEquals("SymEOF", none.get("(EOF)"));
    }

    @Test
    void omittedSettingsDefaultToTheDocumentationsValues() {
        Map<String, String> ids = idsByDescription("SYMBOLS", "SYMBOLS", Fixtures.calc(), "");
        assertEquals("Symbol_Minus", ids.get("'-'"));
    }

    @Test
    void anEmptyPrefixLeavesNoLeadingSeparator() {
        Map<String, String> ids = idsByDescription("SYMBOLS", "SYMBOLS", Fixtures.calc(), "##ID-SYMBOL-PREFIX ''\n");
        assertEquals("Add_Exp", ids.get("<Add Exp>"));
        assertEquals("Eof", ids.get("(EOF)"));
    }

    @Test
    void symbolsAndRulesWithTheSamePrefixNeverCollide() {
        // <Add Exp> the symbol and <Add Exp> ::= <Mult Exp> the rule would both be "PS_ADD_EXP".
        String settings = "##ID-CASE UPPERCASE\n##ID-SEPARATOR '_'\n##ID-SYMBOL-PREFIX 'PS'\n##ID-RULE-PREFIX 'PS'\n";
        String out = Fixtures.expand(settings + "##SYMBOLS\n%ID%\n##END-SYMBOLS\n##RULES\n%ID%\n##END-RULES\n", Fixtures.calc());
        List<String> ids = List.of(out.split("\n"));
        assertEquals(ids.size(), ids.stream().map(String::toLowerCase).distinct().count(), ids.toString());
        assertTrue(ids.contains("PS_ADD_EXP") && ids.contains("PS_ADD_EXP2"), ids.toString());
    }

    @Test
    void differentPrefixesMayShareNames() {
        String out = Fixtures.expand("##ID-CASE UPPERCASE\n##RULES\n%ID%\n##END-RULES\n##SYMBOLS\n%ID%\n##END-SYMBOLS\n", Fixtures.calc());
        assertTrue(out.contains("RULE_ADD_EXP\n") && out.contains("SYMBOL_ADD_EXP\n"));
    }

    @Test
    void settingsInsideABlockOnlyAffectThatBlock() {
        String out = Fixtures.expand("##SYMBOLS\n##ID-CASE UPPERCASE\n%ID%\n##END-SYMBOLS\n##RULES\n%ID%\n##END-RULES\n", Fixtures.calc());
        assertTrue(out.contains("SYMBOL_MINUS\n"), "uppercase inside the symbols block");
        assertTrue(out.contains("Rule_Add_Exp_Plus\n"), "default case again for the rules block");
    }

    // ---- words -----------------------------------------------------------------------------------

    @Test
    void wordsSplitOnSpacesUnderscoresAndPunctuation() {
        assertEquals(List.of("Add", "Exp"), IdentifierGenerator.words("Add Exp"));
        assertEquals(List.of("a", "b", "c"), IdentifierGenerator.words("a_b c"));
        assertEquals(List.of("x", "Plus", "y"), IdentifierGenerator.words("x+y"));
        assertEquals(List.of("Id2"), IdentifierGenerator.words("Id2"));
        assertEquals(List.of(), IdentifierGenerator.words("   "));
    }

    @Test
    void runsOfSpecialCharactersBecomeOneWord() {
        assertEquals(List.of("Minus"), IdentifierGenerator.words("-"));
        assertEquals(List.of("MinusMinus"), IdentifierGenerator.words("--"));
        assertEquals(List.of("LtEq"), IdentifierGenerator.words("<="));
        assertEquals(List.of("ExclamEq"), IdentifierGenerator.words("!="));
    }

    @Test
    void charactersWithoutANameArePassedThroughLiterally() {
        // Matches GOLD Parser Builder's own CharNameShort: its default case returns the character itself,
        // not a synthetic name, for anything outside the ASCII punctuation it does have a name for.
        assertEquals(List.of("\u20AC"), IdentifierGenerator.words("\u20AC"));
        assertEquals(List.of("\u00e9"), IdentifierGenerator.words("\u00e9"));
    }

    @Test
    void identifiersNeverStartWithADigit() {
        var language = Fixtures.compile("\"Start Symbol\" = <S>", "<S> ::= '3d'");
        Map<String, String> ids = idsByDescription("SYMBOLS", "SYMBOLS", language, "##ID-SYMBOL-PREFIX ''\n");
        assertEquals("_3d", ids.get("'3d'"));
    }

    @Test
    void identifiersAreUniqueWithinThemselves() {
        // "a b" and "a_b" and "a-b"... all start from the words a, b.
        var language = Fixtures.compile("\"Start Symbol\" = <S>", "<S> ::= 'a b' | 'a_b' | 'a  b'");
        Map<String, String> ids = idsByDescription("SYMBOLS", "SYMBOLS", language, "");
        assertEquals(ids.size(), ids.values().stream().map(String::toLowerCase).distinct().count(), ids.toString());
    }

    // ---- descriptions ----------------------------------------------------------------------------

    @Test
    void terminalDescriptionsQuoteAndEscape() {
        assertEquals("'+'", SymbolDescriptions.of(new Symbol("+", SymbolType.TERMINAL, 0)));
        assertEquals("Number", SymbolDescriptions.of(new Symbol("Number", SymbolType.TERMINAL, 0)));
        assertEquals("a-b.c_d", SymbolDescriptions.of(new Symbol("a-b.c_d", SymbolType.TERMINAL, 0)));
        assertEquals("'two words'", SymbolDescriptions.of(new Symbol("two words", SymbolType.TERMINAL, 0)));
        assertEquals("''''", SymbolDescriptions.of(new Symbol("'", SymbolType.TERMINAL, 0)));
        assertEquals("'3d'", SymbolDescriptions.of(new Symbol("3d", SymbolType.TERMINAL, 0)));
    }

    @Test
    void specialSymbolsAreWrittenInParentheses() {
        assertEquals("(EOF)", SymbolDescriptions.of(new Symbol("EOF", SymbolType.EOF, 0)));
        assertEquals("(Comment Start)", SymbolDescriptions.of(new Symbol("Comment Start", SymbolType.COMMENT_START, 0)));
        assertEquals("<Exp>", SymbolDescriptions.of(new Symbol("<Exp>", SymbolType.NON_TERMINAL, 0)));
    }

    @Test
    void emptyRulesHaveNoBody() {
        var language = Fixtures.compile("\"Start Symbol\" = <S>", "<S> ::= 'x' <Opt>", "<Opt> ::= 'y' | ");
        String out = Fixtures.expand("##RULES\n%Description%|%ID%\n##END-RULES\n", language);
        assertTrue(out.contains("<Opt> ::=|Rule_Opt\n"), out);
    }
}
