package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Definition;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.DefinitionKind;
import java.util.List;
import org.junit.jupiter.api.Test;

class GrammarDocumentDefinitionsTest {

    private final GrammarDocument doc = GrammarDocument.of(LspFixtures.SAMPLE);

    @Test
    void listsEveryDefinitionInFileOrderWithItsKind() {
        List<DefinitionKind> kinds = doc.definitions().stream().map(Definition::kind).toList();
        assertEquals(List.of(DefinitionKind.PARAMETER, DefinitionKind.SET, DefinitionKind.TERMINAL,
                DefinitionKind.NONTERMINAL, DefinitionKind.NONTERMINAL), kinds);
    }

    @Test
    void namesHaveNoDelimiters() {
        assertEquals(List.of("Start Symbol", "Digit Set", "Number", "Expr", "Term"),
                doc.definitions().stream().map(Definition::name).toList());
    }

    @Test
    void aRuleCoversItsAlternativeLines() {
        Definition expr = doc.definitions().get(3);
        assertEquals("<Expr> ::= <Expr> '+' <Term>\n         | <Term>", doc.sourceOf(expr));
    }

    @Test
    void bodyIsTheTextAfterTheOperator() {
        assertEquals("{Digit Set}+", doc.definitions().get(2).body());
    }

    @Test
    void aMultiWordTerminalNameCoversAllItsWords() {
        GrammarDocument d = GrammarDocument.of("Comment Line = '!'\n");
        assertEquals("Comment Line", d.definitions().get(0).name());
    }

    @Test
    void characterCodeSetsAreNotDefinitions() {
        assertEquals(0, GrammarDocument.of("{#65} = {Letter}\n").definitions().size());
    }

    @Test
    void anIncompleteHeadIsNotADefinition() {
        assertEquals(0, GrammarDocument.of("<A>\n").definitions().size());
    }

    @Test
    void definitionOfLinksAHeadSymbolToItsDefinition() {
        var head = doc.symbols().stream().filter(s -> s.definition() && s.name().equals("Term")).findFirst().orElseThrow();
        assertEquals("<Term> ::= Number", doc.sourceOf(doc.definitionOf(head)));
    }
}
