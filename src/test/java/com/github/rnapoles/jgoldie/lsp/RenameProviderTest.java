package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.rnapoles.jgoldie.lsp.LspFixtures.Cursor;
import java.util.List;
import org.junit.jupiter.api.Test;

class RenameProviderTest {

    private final RenameProvider provider = new RenameProvider();

    private List<?> edits(String marked, String newName) {
        Cursor c = LspFixtures.cursor(marked);
        var edit = provider.rename(LspFixtures.analyse(c), LspFixtures.URI, c.offset(), newName);
        return (List<?>) Json.get(edit, "changes", LspFixtures.URI);
    }

    @Test
    void renamesDefinitionAndEveryUseButNotTheBrackets() {
        List<?> e = edits("<A> ::= x\n<B> ::= <A|>\n", "Z");
        assertEquals(2, e.size());
        assertEquals("Z", Json.string(e.get(0), "newText"));
        assertEquals(1, Json.get(e.get(0), "range", "start", "character")); // after '<'
        assertEquals(2, Json.get(e.get(0), "range", "end", "character"));
    }

    @Test
    void acceptsTheNewNameWithItsDelimiters() {
        assertEquals("Z", Json.string(edits("<A|> ::= x\n", "<Z>").get(0), "newText"));
    }

    @Test
    void renamesASetEverywhere() {
        assertEquals(2, edits("{S|} = {Digit}\nN = {S}+\n", "T").size());
    }

    @Test
    void renamesATerminalAndItsUsesInRules() {
        assertEquals(2, edits("N| = {Digit}+\n<A> ::= N\n", "Num").size());
    }

    @Test
    void refusesANameThatAlreadyExists() {
        assertThrows(RenameProvider.RenameException.class, () -> edits("<A|> ::= x\n<B> ::= y\n", "B"));
    }

    @Test
    void refusesAnInvalidName() {
        assertThrows(RenameProvider.RenameException.class, () -> edits("<A|> ::= x\n", "a>b"));
    }

    @Test
    void refusesToRenameABuiltInSet() {
        assertThrows(RenameProvider.RenameException.class, () -> edits("N = {Dig|it}+\n", "X"));
    }

    @Test
    void prepareReturnsTheNameRangeAndPlaceholder() {
        Cursor c = LspFixtures.cursor("<Ab|c> ::= x\n");
        var r = provider.prepare(LspFixtures.analyse(c), c.offset());
        assertEquals("Abc", r.get("placeholder"));
    }

    @Test
    void prepareReturnsNullWhereThereIsNoName() {
        Cursor c = LspFixtures.cursor("<A> ::= x  |\n");
        assertEquals(null, provider.prepare(LspFixtures.analyse(c), c.offset()));
    }
}
