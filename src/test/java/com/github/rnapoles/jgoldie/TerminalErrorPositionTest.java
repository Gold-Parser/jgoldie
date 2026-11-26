package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import org.junit.jupiter.api.Test;

/** Errors about a terminal point at that terminal, not at the whole grammar. */
class TerminalErrorPositionTest {

    private static String firstError(String grammar) {
        var e = assertThrows(GrammarCompileException.class, () -> new GrammarCompiler().compile(grammar, "t.grm"));
        var span = e.reports().get(0).span();
        return span.line() + ":" + span.column() + " " + (span.endOffset() - span.offset());
    }

    @Test
    void zeroLengthTerminal() {
        assertEquals("3:1 1", firstError("\"Start Symbol\" = <S>\nA = {Letter}+\nC = {Digit}*\n<S> ::= A C\n"));
    }

    @Test
    void ambiguousTerminals() {
        assertEquals("2:1 1", firstError("\"Start Symbol\" = <S>\nA = {Letter}+\nB = {Letter}+\n<S> ::= A B\n"));
    }
}
