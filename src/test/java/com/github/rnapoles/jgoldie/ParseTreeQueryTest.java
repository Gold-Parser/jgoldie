package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.token.ParseTreeQuery;
import com.github.rnapoles.jgoldie.token.Token;
import org.junit.jupiter.api.Test;

class ParseTreeQueryTest {
    private final GoldEngine calc = GoldEngine.fromCgt(TestLanguages.lang("calc.cgt"));
    private final ParseTreeQuery query = new ParseTreeQuery(calc.language());

    @Test
    void matchesNonTerminalsByRule() {
        Token root = calc.parse("1+2").root();
        assertTrue(query.matches(root, "<Add Exp>", "<Add Exp>", "+", "<Mult Exp>"));
        assertFalse(query.matches(root, "<Add Exp>", "<Add Exp>", "-", "<Mult Exp>"));
        assertFalse(query.matches(root, "<Add Exp>", "<Mult Exp>"));
    }

    @Test
    void matchesTerminalsByName() {
        Token number = calc.parse("7").root().traverse(t -> true).iterator().next().firstLeaf();
        assertTrue(query.matches(number, "Number"));
        assertFalse(query.matches(number, "+"));
        assertFalse(query.matches(number, "<Value>"));
    }

    @Test
    void asksAboutNonexistentRulesLoudly() {
        Token root = calc.parse("1").root();
        assertThrows(IllegalArgumentException.class, () -> query.matches(root, "<Add Exp>", "Number"));
        assertThrows(IllegalArgumentException.class, () -> query.matches(root, "<Nope>"));
    }

    @Test
    void findsChildrenByName() {
        Token root = calc.parse("1+2").root();
        assertEquals("+", query.child(root, "+").orElseThrow().name());
        assertEquals("<Mult Exp>", query.child(root, "<Mult Exp>", 0).orElseThrow().name());
        assertTrue(query.child(root, "<Mult Exp>", 1).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> query.child(root, "bogus"));
        assertThrows(IllegalArgumentException.class, () -> query.child(root, "+", -1));
    }

    @Test
    void followsPaths() {
        Token root = calc.parse("1+2").root();
        assertEquals("2", query.requirePath(root, "<Mult Exp>", "<Negate Exp>", "<Value>", "Number").toString());
        assertTrue(query.path(root, "<Mult Exp>", "+").isEmpty());
        assertThrows(IllegalStateException.class, () -> query.requirePath(root, "<Mult Exp>", "+"));
        assertThrows(IllegalStateException.class, () -> query.requireChild(root, "-", 0));
    }
}
