package com.github.rnapoles.jgoldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.model.Language;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

import com.github.rnapoles.jgoldie.template.pgt.PgtTemplateEngine;
import com.github.rnapoles.jgoldie.template.pgt.GeneratorOptions;
import com.github.rnapoles.jgoldie.template.pgt.ProgramTemplate;
import org.junit.jupiter.api.Test;

class CodeGeneratorTest {
    private final Language calc = Fixtures.calc();

    private String expand(String template) {
        return Fixtures.expand(template, calc);
    }

    // ---- the documented examples -----------------------------------------------------------------

    @Test
    void constantsWithDelimitersAndPadding() {
        String out = expand("""
                ##ID-CASE UPPERCASE
                ##DELIMITER ','
                ##SYMBOLS
                %ID.Padded% = %Value.Padded%%Delimiter% // %Description%
                ##END-SYMBOLS
                """);
        String[] lines = out.split("\n");
        assertEquals(14, lines.length);
        assertEquals("SYMBOL_EOF        =  0, // (EOF)", lines[0]);
        assertEquals("SYMBOL_LPAREN     =  4, // '('", lines[4]);
        assertEquals("SYMBOL_NEGATE_EXP = 12, // <Negate Exp>", lines[12]);
        assertEquals("SYMBOL_VALUE      = 13  // <Value>", lines[13], "the last delimiter is blanked, not omitted");
    }

    @Test
    void theDelimiterOfTheLastItemIsSpacesOfTheSameWidth() {
        String out = expand("##DELIMITER ';;'\n##RULES\n%Index%%Delimiter%|\n##END-RULES\n");
        assertTrue(out.startsWith("0;;|\n1;;|\n"), out);
        assertTrue(out.endsWith("8;;|\n9  |\n"), out);
    }

    @Test
    void anEmptyDelimiterIsEmptyEverywhere() {
        assertTrue(expand("##RULES\n%Index%%Delimiter%.\n##END-RULES\n").startsWith("0.\n1.\n"));
    }

    @Test
    void aDelimiterInsideABlockAppliesToThatBlockOnly() {
        String out = expand("""
                ##SYMBOLS
                ##DELIMITER ','
                %Index%%Delimiter%
                ##END-SYMBOLS
                ##RULES
                %Index%%Delimiter%
                ##END-RULES
                """);
        assertTrue(out.contains("0,\n1,\n"), out);
        assertTrue(out.contains("\n0\n1\n2\n"), "rules have no delimiter: " + out);
    }

    @Test
    void aTopLevelDelimiterAppliesFromWhereItAppearsOnward() {
        String out = expand("""
                ##RULES
                %Index%%Delimiter%.
                ##END-RULES
                ##DELIMITER ';'
                ##RULES
                %Index%%Delimiter%.
                ##END-RULES
                ##DELIMITER '|'
                ##RULES
                %Index%%Delimiter%.
                ##END-RULES
                """);
        String[] lines = out.split("\n");
        assertEquals(30, lines.length);
        assertEquals("0.", lines[0]);       // no delimiter yet
        assertEquals("9.", lines[9]);
        assertEquals("0;.", lines[10]);     // ';' from here on
        assertEquals("9 .", lines[19]);     // ...blanked after the last item
        assertEquals("0|.", lines[20]);     // '|' from here on
        assertEquals("9 .", lines[29]);
    }

    @Test
    void nestedBlocksSeeTheirOwnDelimiterAfterTheirLastItem() {
        String out = expand("""
                ##DELIMITER ','
                ##RULES
                rule %Index%%Delimiter%
                ##RULE-SYMBOLS
                  %SymbolIndex%%Delimiter%
                ##END-RULE-SYMBOLS
                ##END-RULES
                """);
        // Rule 0 has the body 10 8 11: the delimiter after the last symbol is blanked within that rule only,
        // while the delimiter after the rule itself is still "," (it is not the last rule).
        assertTrue(out.startsWith("rule 0,\n  10,\n  8,\n  11 \nrule 1,\n"), out);
    }

    // ---- variables --------------------------------------------------------------------------------

    @Test
    void parametersBlock() {
        String out = expand("""
                ##PARAMETERS
                %Name%|%Version%|%Author%|%About%|%CaseSensitive%|%StartSymbol%
                ##END-PARAMETERS
                """);
        assertEquals("Calc|0.01|GOLD Parser Builder and Nick Sabalausky|Basic Calculator Grammar|False|10\n", out);
    }

    @Test
    void trueFalseAndUnsetValuesCustomiseParameterText() {
        String block = "##PARAMETERS\n%CaseSensitive%|%Author%\n##END-PARAMETERS\n";
        assertEquals("False|GOLD Parser Builder and Nick Sabalausky\n", expand(block));
        assertEquals("No|GOLD Parser Builder and Nick Sabalausky\n", expand("##FALSE-VALUE No\n" + block));
        Language language = Fixtures.compile("\"Case Sensitive\" = true", "\"Start Symbol\" = <S>", "<S> ::= 'x'");
        assertEquals("Yes|n/a\n", Fixtures.expand("##TRUE-VALUE Yes\n##UNSET-VALUE n/a\n" + block, language));
        assertEquals("True|(Unknown)\n", Fixtures.expand(block, language), "unchanged without ##UNSET-VALUE");
    }

    @Test
    void xmlVariablesEncodeSpecialCharacters() {
        Language language = Fixtures.compile("\"About\" = 'Fish & <chips> \"x\"'", "\"Name\" = 'A&B'",
                "\"Start Symbol\" = <S>", "<S> ::= '<'");
        String out = Fixtures.expand("##PARAMETERS\n%About.XML%|%Name.XML%\n##END-PARAMETERS\n##SYMBOLS\n%Name.XML%|%Description.XML%\n##END-SYMBOLS\n", language);
        assertTrue(out.startsWith("Fish &amp; &lt;chips&gt; &quot;x&quot;|A&amp;B\n"), out);
        assertTrue(out.contains("&lt;|&apos;&lt;&apos;\n"), out);
    }

    @Test
    void outputFileVariablesComeFromTheTargetPath() {
        ProgramTemplate template = ProgramTemplate.parse("##PARAMETERS\n%OutputFile%|%OutputFileBase%|%OutputFilePath%|%OutputPath%\n##END-PARAMETERS\n", "t");
        PgtTemplateEngine generator = new PgtTemplateEngine(GeneratorOptions.defaults().withLineSeparator("\n"));

        Path target = Path.of("some", "dir", "Simple.cs");
        String out = generator.generate(template, calc, target);
        String sep = java.io.File.separator;
        assertEquals("Simple.cs|Simple|" + target + "|some" + sep + "dir" + sep + "\n", out);
        assertEquals("|||\n", generator.generate(template, calc), "empty when no target is known");
    }

    @Test
    void symbolVariables() {
        String out = expand("##SYMBOLS\n%Index%/%Value%/%Kind%/%Name%/%Description%\n##END-SYMBOLS\n");
        String[] lines = out.split("\n");
        assertEquals("0/0/3/EOF/(EOF)", lines[0]);
        assertEquals("4/4/1/(/'('", lines[4]);
        assertEquals("9/9/1/Number/Number", lines[9]);
        assertEquals("10/10/0/Add Exp/<Add Exp>", lines[10], "%Name% has no angle brackets; the description does");
    }

    @Test
    void ruleVariables() {
        String out = expand("##RULES\n%Index%:%NonterminalIndex%:%SymbolCount%:%Description%\n##END-RULES\n");
        String[] lines = out.split("\n");
        assertEquals("0:10:3:<Add Exp> ::= <Add Exp> '+' <Mult Exp>", lines[0]);
        assertEquals("8:13:1:<Value> ::= Number", lines[8]);
        assertEquals("9:13:3:<Value> ::= '(' <Add Exp> ')'", lines[9]);
    }

    @Test
    void ruleSymbolsListTheBodyInOrder() {
        String out = expand("##RULES\n##RULE-SYMBOLS\n%SymbolIndex% \n##END-RULE-SYMBOLS\n##END-RULES\n");
        assertTrue(out.startsWith("10 \n8 \n11 \n"), out);
    }

    @Test
    void tableCountsAreAvailableWithAndWithoutTheWrapperBlock() {
        assertEquals("14\n", expand("##SYMBOL-TABLE\n%Count%\n##END-SYMBOL-TABLE\n"));
        assertTrue(expand("##SYMBOLS\n%Count%\n##END-SYMBOLS\n").startsWith("14\n14\n"));
        assertEquals("10\n", expand("##RULE-TABLE\n%Count%\n##END-RULE-TABLE\n"));
        assertEquals("8\n", expand("##CHAR-SET-TABLE\n%Count%\n##END-CHAR-SET-TABLE\n"));
        assertEquals("9 0\n", expand("##DFA-TABLE\n%Count% %InitialState%\n##END-DFA-TABLE\n"));
        assertEquals("19 0\n", expand("##LALR-TABLE\n%Count% %InitialState%\n##END-LALR-TABLE\n"));
    }

    @Test
    void charSetVariables() {
        String out = expand("""
                ##CHAR-SET-TABLE
                ##DELIMITER ','
                ##RANGE-CHARS '-'
                ##CHAR-SETS
                %Index%|%CharCount%|%Chars.List%|%Chars.RangeList%|%Chars.XML%
                ##END-CHAR-SETS
                ##END-CHAR-SET-TABLE
                """);
        String[] lines = out.split("\n");
        assertEquals("0|7|9, 10, 11, 12, 13, 32, 160|9-13, 32, 160|&#9;&#10;&#11;&#12;&#13; &#160;", lines[0]);
        assertEquals("1|1|45|45|-", lines[1]);
    }

    @Test
    void theRangeSeparatorDefaultsToTwoDots() {
        Language language = Fixtures.compile("\"Start Symbol\" = <S>", "D = {Digit}+", "<S> ::= D");
        String out = Fixtures.expand("##CHAR-SETS\n%Chars.RangeList%\n##END-CHAR-SETS\n", language);
        assertTrue(out.contains("48..57\n"), out);
    }

    @Test
    void charactersCanBeListedOneByOne() {
        String out = expand("##CHAR-SETS\n##CHARS\n%UnicodeIndex%%Delimiter%\n##END-CHARS\n##END-CHAR-SETS\n");
        assertTrue(out.startsWith("9\n10\n11\n12\n13\n32\n160\n45\n40\n41\n"), out);
    }

    @Test
    void dfaVariables() {
        String out = expand("##DFA-TABLE\n##DFA-STATES\nS%Index% accept=%AcceptIndex% edges=%EdgeCount%\n##DFA-EDGES\n  set %CharSetIndex% -> %Target%\n##END-DFA-EDGES\n##END-DFA-STATES\n##END-DFA-TABLE\n");
        assertTrue(out.startsWith("S0 accept=-1 edges=8\n  set 0 -> 1\n  set 1 -> 2\n"), out);
        assertTrue(out.contains("S1 accept=2 edges=1\n  set 0 -> 1\n"), out);
    }

    @Test
    void lalrVariables() {
        String out = expand("##LALR-STATES\nState %Index% (%ActionCount%)\n##LALR-ACTIONS\n %SymbolIndex% %Action% %Action.Name% %Value%\n##END-LALR-ACTIONS\n##END-LALR-STATES\n");
        assertTrue(out.startsWith("State 0 (7)\n 10 3 Goto 4\n 11 3 Goto 5\n 12 3 Goto 6\n 3 1 Shift 1\n"), out);
        assertTrue(out.contains("Reduce Rule"), out);
        assertTrue(out.contains(" 0 4 Accept 0\n"), "the accept action on EOF");
    }

    @Test
    void variableNamesAreCaseInsensitive() {
        assertEquals("0 0 0\n", expand("##RULES\n%INDEX% %index% %Index%\n##END-RULES\n").substring(0, 6));
    }

    // ---- the % character -------------------------------------------------------------------------

    @Test
    void unknownVariablesAndPrintfFormatsAreLeftAlone() {
        String out = expand("""
                printf("%s at line %d, %02X%%", x);
                %Nope% and %Index% outside any block
                ##RULES
                a%Nope%b %Index%
                ##END-RULES
                100% done
                """);
        assertTrue(out.startsWith("printf(\"%s at line %d, %02X%\", x);\n%Nope% and %Index% outside any block\n"), out);
        assertTrue(out.contains("a%Nope%b 0\n"), out);
        assertTrue(out.endsWith("100% done\n"), out);
    }

    @Test
    void aNonVariableMatchDoesNotSwallowTheNextVariable() {
        String out = expand("##RULES\n%d%Index%\n##END-RULES\n");
        assertTrue(out.startsWith("%d0\n"), out);
        assertTrue(expand("##RULES\n50% %Index%\n##END-RULES\n").startsWith("50% 0\n"));
    }

    @Test
    void twoPercentSignsAreOneLiteralPercentSign() {
        assertEquals("100% sure %Index%\n", expand("100%% sure %%Index%%\n"));
        assertEquals("%\n", expand("%%\n"));
        assertTrue(expand("##RULES\n%Index%%%Index%\n##END-RULES\n").startsWith("0%Index%\n"));
    }

    @Test
    void columnDirectivePadsToTheGivenColumn() {
        assertEquals("ab   |\n", expand("ab%COL:5%|\n"));
        assertEquals("abcdef|\n", expand("abcdef%col:3%|\n"), "already past the column: nothing is added");
        assertEquals("x\n  y\n", expand("x\n%COL:2%y\n"), "columns restart after a line break");
        assertTrue(expand("##RULES\n%Index%%COL:4%|\n##END-RULES\n").startsWith("0   |\n"));
        assertEquals("%COL:%|%COL:x%\n", expand("%COL:%|%COL:x%\n"), "malformed directives stay literal");
    }

    @Test
    void adjacentVariablesAreBothExpanded() {
        assertTrue(expand("##RULES\n%Index%%Index%%Index%\n##END-RULES\n").startsWith("000\n"));
    }

    // ---- lines -----------------------------------------------------------------------------------

    @Test
    void lineEndingsAreNormalisedToTheRequestedSeparator() {
        ProgramTemplate template = ProgramTemplate.parse("a\r\nb\nc\r##RULE-TABLE\r\nn=%Count%\r\n##END-RULE-TABLE\r\nd\n", "t");
        assertEquals("a|b|c|n=10|d|", new PgtTemplateEngine(GeneratorOptions.defaults().withLineSeparator("|")).generate(template, calc));
        assertEquals("a\r\nb\r\nc\r\nn=10\r\nd\r\n",
                new PgtTemplateEngine(GeneratorOptions.defaults().withLineSeparator("\r\n")).generate(template, calc));
    }

    @Test
    void aMissingFinalNewlineIsKeptAndTagLinesProduceNothing() {
        assertEquals("a\nb", expand("a\nb"));
        assertEquals("a\n", expand("a\n##RULES\n##END-RULES"), "the tag lines vanish, even without a final newline");
    }

    @Test
    void emptyBodiesAndEmptyTemplatesWork() {
        assertEquals("", expand(""));
        assertEquals("", expand("##RULES\n##END-RULES\n"));
        assertEquals("\n", expand("\n"));
    }

    @Test
    void generatingTwiceGivesTheSameText() {
        ProgramTemplate template = Fixtures.loadTemplate("Generic_-_All_Tables");
        PgtTemplateEngine generator = new PgtTemplateEngine(GeneratorOptions.defaults().withLineSeparator("\n"));
        assertEquals(generator.generate(template, calc), generator.generate(template, calc));
    }

    // ---- files -----------------------------------------------------------------------------------

    @Test
    void generateToFileWritesWithTheChosenEncodingAndCreatesFolders() throws Exception {
        Path dir = Files.createTempDirectory("goldie-gen");
        try {
            Path target = dir.resolve("deep").resolve("er").resolve("Out.txt");
            ProgramTemplate template = ProgramTemplate.parse(
                    "##PARAMETERS\ncaf\u00e9 %OutputFile%\n##END-PARAMETERS\n", "t");
            GeneratorOptions options = GeneratorOptions.defaults().withLineSeparator("\n");

            new PgtTemplateEngine(options).generateToFile(template, calc, target);
            assertEquals("caf\u00e9 Out.txt\n", Files.readString(target, StandardCharsets.UTF_8));
            assertEquals(14, Files.size(target), "UTF-8 needs two bytes for the e-acute");

            new PgtTemplateEngine(options.withCharset(StandardCharsets.ISO_8859_1)).generateToFile(template, calc, target);
            assertEquals(13, Files.size(target), "ISO-8859-1 needs one");
            assertEquals((byte) 0xE9, Files.readAllBytes(target)[3]);
        } finally {
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
    }

    @Test
    void anUnwritableTargetIsReported() {
        ProgramTemplate template = ProgramTemplate.parse("x\n", "t");
        assertThrows(GoldieException.class,
                () -> new PgtTemplateEngine().generateToFile(template, calc, Path.of("pom.xml", "cannot-be-a-folder.txt")));
    }

    @Test
    void optionsValidateTheirArguments() {
        assertThrows(NullPointerException.class, () -> new GeneratorOptions(null, StandardCharsets.UTF_8));
        assertThrows(NullPointerException.class, () -> new PgtTemplateEngine(null));
        assertFalse(GeneratorOptions.defaults().lineSeparator().isEmpty());
    }
}
