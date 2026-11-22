package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.lsp.LspFixtures.Cursor;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DefinitionProviderTest {

    private final DefinitionProvider provider = new DefinitionProvider();

    private List<Map<String, Object>> definitionAt(String marked) {
        Cursor c = LspFixtures.cursor(marked);
        return provider.definition(LspFixtures.analyse(c), LspFixtures.URI, c.offset());
    }

    @Test
    void nonterminalUseGoesToItsRule() {
        List<Map<String, Object>> r = definitionAt("<A> ::= <B|>\n<B> ::= x\n");
        assertEquals(1, r.size());
        assertEquals(1, Json.get(r.get(0), "range", "start", "line"));
    }

    @Test
    void setUseGoesToItsDefinition() {
        List<Map<String, Object>> r = definitionAt("{S} = {Digit}\nN = {S|}+\n<A> ::= N\n");
        assertEquals(0, Json.get(r.get(0), "range", "start", "line"));
    }

    @Test
    void terminalUseInARuleGoesToItsDefinition() {
        List<Map<String, Object>> r = definitionAt("N = {Digit}+\n<A> ::= N|\n");
        assertEquals(0, Json.get(r.get(0), "range", "start", "line"));
    }

    @Test
    void nonterminalWithSeveralRulesReturnsEachOfThem() {
        assertEquals(2, definitionAt("<A> ::= x\n<A> ::= y\n<B> ::= <A|>\n").size());
    }

    @Test
    void builtInSetHasNoDefinition() {
        assertTrue(definitionAt("N = {Dig|it}+\n").isEmpty());
    }

    @Test
    void positionOutsideAnyNameHasNoDefinition() {
        assertTrue(definitionAt("<A> ::= x|\n").isEmpty());
    }
}
