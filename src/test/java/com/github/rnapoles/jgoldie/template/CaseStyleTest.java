package com.github.rnapoles.jgoldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;

import com.github.rnapoles.jgoldie.template.pgt.CaseStyle;
import org.junit.jupiter.api.Test;

class CaseStyleTest {

    /** The result of every style, in the order of {@link CaseStyle#values()}. */
    private static void check(String input, String proper, String upper, String lower, String pascal, String camel,
                              String kebab, String kebabUpper, String snake, String snakeUpper) {
        List<String> expected = List.of(proper, upper, lower, pascal, camel, kebab, kebabUpper, snake, snakeUpper);
        List<String> actual = Arrays.stream(CaseStyle.values()).map(style -> style.apply(input)).toList();
        assertEquals(expected, actual, "for \"" + input + "\"");
    }

    @Test
    void thereIsAFilterForEachStyleInOrder() {
        assertEquals(List.of("ProperCase", "Uppercase", "Lowercase", "PascalCase", "CamelCase", "KebabCase",
                        "KebabUpperCase", "SnakeCase", "SnakeUpperCase"),
                Arrays.stream(CaseStyle.values()).map(CaseStyle::filterName).toList());
    }

    @Test
    void wordsSeparatedBySpaces() {
        check("Add Exp", "Add Exp", "ADD EXP", "add exp", "AddExp", "addExp", "add-exp", "ADD-EXP",
                "add_exp", "ADD_EXP");
    }

    @Test
    void acronymsAreSplitBeforeTheirLastCapital() {
        check("XMLParser", "Xmlparser", "XMLPARSER", "xmlparser", "XmlParser", "xmlParser", "xml-parser",
                "XML-PARSER", "xml_parser", "XML_PARSER");
    }

    @Test
    void camelCaseInputIsSplitIntoWords() {
        check("addExp", "Addexp", "ADDEXP", "addexp", "AddExp", "addExp", "add-exp", "ADD-EXP",
                "add_exp", "ADD_EXP");
    }

    @Test
    void underscoresAndHyphensSeparateWords() {
        check("ADD_EXP", "Add_Exp", "ADD_EXP", "add_exp", "AddExp", "addExp", "add-exp", "ADD-EXP",
                "add_exp", "ADD_EXP");
        check("hello world-foo", "Hello World-Foo", "HELLO WORLD-FOO", "hello world-foo", "HelloWorldFoo",
                "helloWorldFoo", "hello-world-foo", "HELLO-WORLD-FOO", "hello_world_foo", "HELLO_WORLD_FOO");
        check("SYMBOL_ADD_EXP", "Symbol_Add_Exp", "SYMBOL_ADD_EXP", "symbol_add_exp", "SymbolAddExp", "symbolAddExp",
                "symbol-add-exp", "SYMBOL-ADD-EXP", "symbol_add_exp", "SYMBOL_ADD_EXP");
    }

    @Test
    void punctuationAroundWordsIsDropped() {
        check("<Add Exp>", "<Add Exp>", "<ADD EXP>", "<add exp>", "AddExp", "addExp", "add-exp", "ADD-EXP",
                "add_exp", "ADD_EXP");
    }

    @Test
    void textMadeOnlyOfPunctuationBecomesTheNamesOfTheCharacters() {
        check("+", "+", "+", "+", "Plus", "plus", "plus", "PLUS", "plus", "PLUS");
        check("--", "--", "--", "--", "Minusminus", "minusminus", "minusminus", "MINUSMINUS",
                "minusminus", "MINUSMINUS");
        check("<=", "<=", "<=", "<=", "Lteq", "lteq", "lteq", "LTEQ", "lteq", "LTEQ");
        check("- -", "- -", "- -", "- -", "MinusMinus", "minusMinus", "minus-minus", "MINUS-MINUS",
                "minus_minus", "MINUS_MINUS");
    }

    @Test
    void digitsStayWithTheirWord() {
        check("Id2", "Id2", "ID2", "id2", "Id2", "id2", "id2", "ID2", "id2", "ID2");
        check("v2Beta", "V2beta", "V2BETA", "v2beta", "V2Beta", "v2Beta", "v2-beta", "V2-BETA",
                "v2_beta", "V2_BETA");
        check("3d", "3d", "3D", "3d", "3d", "3d", "3d", "3D", "3d", "3D");
    }

    @Test
    void nonAsciiLettersAreLetters() {
        check("caf\u00e9 au lait", "Caf\u00e9 Au Lait", "CAF\u00c9 AU LAIT", "caf\u00e9 au lait", "Caf\u00e9AuLait",
                "caf\u00e9AuLait", "caf\u00e9-au-lait", "CAF\u00c9-AU-LAIT", "caf\u00e9_au_lait", "CAF\u00c9_AU_LAIT");
    }

    @Test
    void emptyAndBlankTextGiveNothingToJoin() {
        check("", "", "", "", "", "", "", "", "", "");
        check("   ", "   ", "   ", "   ", "", "", "", "", "", "");
    }

    @Test
    void snakeCaseIsKebabCaseWithUnderscores() {
        assertEquals("add_exp", CaseStyle.SNAKE_CASE.apply("Add Exp"));
        assertEquals("ADD_EXP", CaseStyle.SNAKE_UPPER_CASE.apply("Add Exp"));
        assertEquals("symbol_add_exp", CaseStyle.SNAKE_CASE.apply("Symbol_Add_Exp"));
        assertEquals("SYMBOL_ADD_EXP", CaseStyle.SNAKE_UPPER_CASE.apply("Symbol_Add_Exp"));
        assertEquals("RULE_EXP_ID_PLUS", CaseStyle.SNAKE_UPPER_CASE.apply("Rule_Exp_Id_Plus"));
        assertEquals("plus", CaseStyle.SNAKE_CASE.apply("+"));
        assertEquals("PLUS", CaseStyle.SNAKE_UPPER_CASE.apply("+"));
        assertEquals("", CaseStyle.SNAKE_CASE.apply(""));
    }

    @Test
    void properCaseKeepsEverythingButTheLetters() {
        assertEquals("Hello, World! It'S 9am", CaseStyle.PROPER_CASE.apply("hELLO, wORLD! it's 9AM"));
    }
}
