package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import org.junit.jupiter.api.Test;

/** The values a single character code may have: 1 to 55295 (&D7FF) or 56320 (&DC00) to 65519 (&FFEF). */
class CharCodeRangeValidationTest {

    private static void compile(String pattern) {
        new GrammarCompiler().compile("\"Start Symbol\" = <S>\nA = " + pattern + "\n<S> ::= A\n", "t.grm");
    }

    private static void assertRejected(String pattern) {
        GrammarCompileException e = assertThrows(GrammarCompileException.class, () -> compile(pattern), pattern);
        assertTrue(e.reports().get(0).message().contains("out of range"), e.reports().get(0).message());
    }

    @Test
    void acceptsTheLimitsOfTheTwoValidIntervals() {
        compile("{#1}");
        compile("{#55295}");
        compile("{#56320}");
        compile("{#65519}");
        compile("{&1}");
        compile("{&D7FF}");
        compile("{&DC00}");
        compile("{&FFEF}");
    }

    @Test
    void rejectsZero() {
        assertRejected("{#0}");
    }

    @Test
    void rejectsTheSurrogateHighHalfGap() {
        assertRejected("{#55296}");
        assertRejected("{&D800}");
    }

    @Test
    void rejectsTheSpecialsAfterFFEF() {
        assertRejected("{#65520}");
        assertRejected("{&FFF0}");
    }

    @Test
    void rangesMayEndAtFFFFAsRealGrammarsDo() {
        compile("{&20 .. &FFFF}");
        compile("{#32 .. #65535}");
    }

    @Test
    void theErrorPointsAtTheCodeNotAtTheTopOfTheGrammar() {
        String grammar = "\"Start Symbol\" = <S>\nId = {Letter}+\nBad = {#0}\n<S> ::= Id\n";
        GrammarCompileException e = assertThrows(GrammarCompileException.class,
                () -> new GrammarCompiler().compile(grammar, "t.grm"));
        var span = e.reports().get(0).span();
        assertTrue(span.line() == 3 && span.column() == 7, span.line() + ":" + span.column());
    }

    @Test
    void anUndefinedSetInATerminalPointsAtItsName() {
        String grammar = "\"Start Symbol\" = <S>\nId = {Nope}+\n<S> ::= Id\n";
        GrammarCompileException e = assertThrows(GrammarCompileException.class,
                () -> new GrammarCompiler().compile(grammar, "t.grm"));
        var span = e.reports().get(0).span();
        assertTrue(span.line() == 2 && span.column() == 6, span.line() + ":" + span.column());
    }
}
