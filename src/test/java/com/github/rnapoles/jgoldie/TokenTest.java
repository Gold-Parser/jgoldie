package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.CommentMode;
import com.github.rnapoles.jgoldie.token.NonTerminalToken;
import com.github.rnapoles.jgoldie.token.SourceSpan;
import com.github.rnapoles.jgoldie.token.TerminalToken;
import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.token.TokenToStringMode;
import com.github.rnapoles.jgoldie.token.TokenTraversal;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import org.junit.jupiter.api.Test;

class TokenTest {
    private final GoldEngine calc = GoldEngine.fromCgt(TestLanguages.lang("calc.cgt"));

    private static TerminalToken terminal(String name, String text, int start) {
        return new TerminalToken(new Symbol(name, SymbolType.TERMINAL, 1), text,
                new SourceSpan("f", 1, start + 1, start, start + text.length()), CommentMode.NONE);
    }

    private static NonTerminalToken nonTerminal(String name, Token... children) {
        return new NonTerminalToken(new Symbol(name, SymbolType.NON_TERMINAL, 2), List.of(children), 0);
    }

    @Test
    void renderingModes() {
        Token root = calc.parse("(1 + 2) * 3").root();
        assertEquals("(1+2)*3", root.toString(TokenToStringMode.COMPACT));
        assertEquals("( 1 + 2 ) * 3", root.toString(TokenToStringMode.COMPACT_WITH_SPACES));
        assertEquals("(1+2)*3", root.toString(TokenToStringMode.SMART));
        assertEquals("(1+2)*3", root.toString(TokenToStringMode.FULL));
        assertEquals(root.toString(TokenToStringMode.SMART), root.toString());
    }

    @Test
    void smartModeSeparatesWordsThatWouldFuse() {
        Token tree = nonTerminal("<Decl>", terminal("int", "int", 0), terminal("Id", "x_1", 4), terminal(";", ";", 7));
        assertEquals("intx_1;", tree.toString(TokenToStringMode.COMPACT));
        assertEquals("int x_1;", tree.toString(TokenToStringMode.SMART));
    }

    @Test
    void emptyNonTerminalsAreSkippedWhenRendering() {
        Token empty = nonTerminal("<Opt>");
        Token tree = nonTerminal("<Decl>", terminal("a", "a", 0), empty, terminal("b", "b", 1));
        assertEquals("a b", tree.toString(TokenToStringMode.SMART));
        assertEquals("a b", tree.toString(TokenToStringMode.COMPACT_WITH_SPACES));
        assertEquals("ab", tree.toString(TokenToStringMode.COMPACT));
    }

    @Test
    void nonTerminalPositionComesFromItsFirstAndLastLeaves() {
        Token tree = nonTerminal("<X>", terminal("a", "aa", 5), nonTerminal("<Y>", terminal("b", "bbb", 9)));
        assertEquals(5, tree.srcIndexStart());
        assertEquals(12, tree.srcIndexEnd());
        assertEquals(7, tree.srcLength());
        assertEquals("f", tree.file());
        assertEquals(6, tree.column());
    }

    @Test
    void aSubtreeWithNoTerminalsHasNoPositionAndDoesNotRecurseForever() {
        // Regression: the original D implementation overflowed the stack here.
        Token tree = nonTerminal("<A>", nonTerminal("<E>"), nonTerminal("<E>"));
        assertSame(tree, tree.firstLeaf());
        assertSame(tree, tree.lastLeaf());
        assertEquals(0, tree.line());
        assertEquals("", tree.file());
        assertEquals("", tree.toString());
    }

    @Test
    void firstAndLastLeafSkipEmptySubtrees() {
        TerminalToken a = terminal("a", "a", 0);
        TerminalToken b = terminal("b", "b", 1);
        Token tree = nonTerminal("<X>", nonTerminal("<E>"), a, nonTerminal("<E>"), b, nonTerminal("<E>"));
        assertSame(a, tree.firstLeaf());
        assertSame(b, tree.lastLeaf());
    }

    @Test
    void terminalAndNonTerminalSymbolsAreNotInterchangeable() {
        Symbol nt = new Symbol("<X>", SymbolType.NON_TERMINAL, 0);
        Symbol t = new Symbol("x", SymbolType.TERMINAL, 1);
        assertThrows(IllegalArgumentException.class, () -> new TerminalToken(nt, "", SourceSpan.unknown(), CommentMode.NONE));
        assertThrows(IllegalArgumentException.class, () -> new NonTerminalToken(t, List.of(), 0));
    }

    @Test
    void childrenAreImmutable() {
        Token tree = nonTerminal("<X>", terminal("a", "a", 0));
        assertThrows(UnsupportedOperationException.class, () -> tree.children().clear());
    }

    @Test
    void namesAndTypes() {
        Token t = terminal("Number", "1", 0);
        assertEquals("Terminal", t.typeName());
        assertEquals("Terminal.Number", t.fullName());
        assertEquals(-1, t.ruleId());
        assertTrue(t.children().isEmpty());
    }

    @Test
    void traversalVisitsDescendantsPreOrder() {
        Token root = calc.parse("1+2").root();
        List<String> names = new ArrayList<>();
        for (Token t : root.traverse()) {
            names.add(t.name());
        }
        assertEquals(List.of("<Add Exp>", "<Mult Exp>", "<Negate Exp>", "<Value>", "Number", "+",
                "<Mult Exp>", "<Negate Exp>", "<Value>", "Number"), names);
    }

    @Test
    void traversalCanSkipChildren() {
        Token root = calc.parse("1+2").root();
        List<String> names = new ArrayList<>();
        TokenTraversal walk = root.traverse();
        while (walk.hasNext()) {
            Token t = walk.next();
            names.add(t.name());
            if (t.name().equals("<Mult Exp>")) {
                walk.skipChildren();
            }
        }
        assertEquals(List.of("<Add Exp>", "<Mult Exp>", "+", "<Mult Exp>"), names);
    }

    @Test
    void traversalWithPredicatePrunesFailingSubtrees() {
        Token root = calc.parse("1+2").root();
        List<String> names = new ArrayList<>();
        root.traverse(t -> !t.name().equals("<Value>")).forEach(t -> names.add(t.name()));
        assertEquals(List.of("<Add Exp>", "<Mult Exp>", "<Negate Exp>", "+", "<Mult Exp>", "<Negate Exp>"), names);
    }

    @Test
    void skipChildrenAfterPeekingIsRejected() {
        Token root = calc.parse("1").root();
        TokenTraversal walk = root.traverse();
        walk.next();
        assertTrue(walk.hasNext());
        assertThrows(IllegalStateException.class, walk::skipChildren);
    }

    @Test
    void traversalOfLeafIsEmpty() {
        TokenTraversal walk = terminal("a", "a", 0).traverse();
        assertFalse(walk.hasNext());
        assertThrows(NoSuchElementException.class, walk::next);
    }

    @Test
    void iteratingATokenIteratesItsChildren() {
        Token root = calc.parse("1+2").root();
        int count = 0;
        for (Token child : root) {
            assertNotNull(child);
            count++;
        }
        assertEquals(3, count);
    }
}
