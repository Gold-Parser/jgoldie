package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.rnapoles.jgoldie.lsp.LspFixtures.Cursor;
import org.junit.jupiter.api.Test;

class ReferencesProviderTest {

    private final DefinitionProvider provider = new DefinitionProvider();
    private static final String TEXT = "<A> ::= x\n<B> ::= <A|>\n<C> ::= <A>\n";

    @Test
    void includesTheDeclarationWhenAsked() {
        Cursor c = LspFixtures.cursor(TEXT);
        assertEquals(3, provider.references(LspFixtures.analyse(c), LspFixtures.URI, c.offset(), true).size());
    }

    @Test
    void leavesOutTheDeclarationOtherwise() {
        Cursor c = LspFixtures.cursor(TEXT);
        assertEquals(2, provider.references(LspFixtures.analyse(c), LspFixtures.URI, c.offset(), false).size());
    }
}
