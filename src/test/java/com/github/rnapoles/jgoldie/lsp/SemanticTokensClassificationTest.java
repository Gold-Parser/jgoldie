package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SemanticTokensClassificationTest {

    @Test
    void ruleIsNonterminalOperatorTerminalAndLiteral() {
        assertEquals(List.of("0:0+3 type declaration", "0:4+3 operator", "0:8+1 variable", "0:10+3 string"),
                SemanticFixtures.highlight("<A> ::= N 'x'\n").subList(0, 4));
    }

    @Test
    void parameterNameIsAProperty() {
        assertEquals("0:0+14 property", SemanticFixtures.highlight("\"Start Symbol\" = <A>\n<A> ::= x\n").get(0));
    }

    @Test
    void definedSetIsAnEnumWithDeclaration() {
        assertEquals("0:0+3 enum declaration", SemanticFixtures.highlight("{S} = {Digit}\n").get(0));
    }

    @Test
    void builtInSetIsMarkedDefaultLibrary() {
        assertEquals("0:6+7 enum defaultLibrary", SemanticFixtures.highlight("{S} = {Digit}\n").get(2));
    }

    @Test
    void aSetDefinedInTheFileShadowsTheBuiltInOne() {
        assertTrue(SemanticFixtures.highlight("{Digit} = [01]\nN = {Digit}+\n").stream()
                .noneMatch(t -> t.contains("defaultLibrary")));
    }

    @Test
    void setLiteralIsARegexp() {
        assertTrue(SemanticFixtures.highlight("{S} = [abc]\n").contains("0:6+5 regexp"));
    }

    @Test
    void terminalDefinitionNameIsAVariableWithDeclaration() {
        assertEquals("0:0+6 variable declaration", SemanticFixtures.highlight("Number = {Digit}+\n").get(0));
    }

    @Test
    void everyWordOfAMultiWordTerminalNameIsATerminal() {
        List<String> t = SemanticFixtures.highlight("Comment Line = '!'\n");
        assertEquals("0:0+7 variable declaration", t.get(0));
        assertEquals("0:8+4 variable", t.get(1));
    }

    @Test
    void charactersInATerminalPatternAreLiterals() {
        assertEquals("0:7+3 string", SemanticFixtures.highlight("Word = abc\n").get(2));
    }

    @Test
    void emptyTextHasNoTokens() {
        assertTrue(SemanticFixtures.highlight("").isEmpty());
    }
}
