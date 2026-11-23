package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GrammarDocumentCharCodesTest {

    @Test
    void characterCodesAreNotSetNames() {
        GrammarDocument d = GrammarDocument.of("A = {#65} {&41 .. &46}\n{S} = {#65 .. &46}\n");
        assertTrue(d.symbols().stream().noneMatch(s -> s.name().contains("#") || s.name().contains("&")),
                d.symbols().toString());
    }

    @Test
    void namedSetsNextToCharacterCodesAreStillIndexed() {
        GrammarDocument d = GrammarDocument.of("{S} = {#65}\nA = {S}\n");
        assertEquals(2, d.symbols().stream().filter(s -> s.kind() == GrammarDocument.Kind.SET).count());
    }

    @Test
    void renameRefusesToTreatACharacterCodeAsASet() {
        GrammarDocument d = GrammarDocument.of("A = {#65}\n");
        assertEquals(null, new RenameProvider().prepare(d, 6));
    }
}
