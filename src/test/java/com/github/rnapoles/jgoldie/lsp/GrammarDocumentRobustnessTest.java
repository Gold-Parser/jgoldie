package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Kind;
import org.junit.jupiter.api.Test;

class GrammarDocumentRobustnessTest {

    @Test
    void ignoresNamesInLineComments() {
        GrammarDocument d = GrammarDocument.of("<A> ::= x ! <B>\n");
        assertEquals(1, d.symbols().stream().filter(s -> s.kind() == Kind.NONTERMINAL).count());
    }

    @Test
    void ignoresNamesInBlockComments() {
        GrammarDocument d = GrammarDocument.of("!* <B>\n{C} *!\n<A> ::= x\n");
        assertEquals(1, d.symbols().size() - d.symbols().stream().filter(s -> s.kind() == Kind.TERMINAL).count());
    }

    @Test
    void indexesDefinitionsDespiteASyntaxErrorBeforeThem() {
        GrammarDocument d = GrammarDocument.of("@@@ ???\n<A> ::= x\n<B> ::= <A>\n");
        assertEquals(2, d.occurrencesOf(d.symbols().stream().filter(s -> s.name().equals("A")).findFirst().orElseThrow()).size());
    }

    @Test
    void aTerminalBodyEndingInPlusDoesNotSwallowTheNextDefinition() {
        GrammarDocument d = GrammarDocument.of("Number = {Digit}+\n<A> ::= Number\n");
        assertEquals(1, d.symbols().stream().filter(s -> s.kind() == Kind.NONTERMINAL && s.definition()).count());
    }

    @Test
    void emptyTextHasNoSymbols() {
        assertEquals(0, GrammarDocument.of("").symbols().size());
    }
}
