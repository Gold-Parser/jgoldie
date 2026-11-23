package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.model.Language;
import org.junit.jupiter.api.Test;

/** Character sets given by code point: {@code {#65}}, {@code {&41}} and ranges {@code {#65 .. &46}}. */
class CharCodeSetsTest {

    /** A language whose only terminal {@code A} is the given set pattern, e.g. {@code {#65}+}. */
    private static GoldEngine engine(String pattern) {
        String grm = "\"Start Symbol\" = <S>\nA = " + pattern + "\n<S> ::= A\n";
        Language language = new GrammarCompiler().compile(grm, "t.grm").language();
        return GoldEngine.of(language);
    }

    private static boolean accepts(String pattern, String input) {
        return !engine(pattern).lex(input).hasErrors();
    }

    @Test
    void decimalCodeIsOneCharacter() {
        assertTrue(accepts("{#65}", "A"));
        assertFalse(accepts("{#65}", "B"));
    }

    @Test
    void hexadecimalCodeIsOneCharacter() {
        assertTrue(accepts("{&41}", "A"));
        assertFalse(accepts("{&41}", "B"));
    }

    @Test
    void hexadecimalDigitsAreCaseInsensitive() {
        assertTrue(accepts("{&e9}", "é") && accepts("{&E9}", "é"));
    }

    @Test
    void decimalRangeCoversBothEnds() {
        assertTrue(accepts("{#65 .. #70}", "A") && accepts("{#65 .. #70}", "F"));
        assertFalse(accepts("{#65 .. #70}", "G"));
    }

    @Test
    void hexadecimalRangeCoversBothEnds() {
        assertTrue(accepts("{&41 .. &46}", "A") && accepts("{&41 .. &46}", "F"));
        assertFalse(accepts("{&41 .. &46}", "@"));
    }

    @Test
    void rangeMayMixDecimalAndHexadecimal() {
        assertTrue(accepts("{#65 .. &46}", "C"));
        assertFalse(accepts("{#65 .. &46}", "G"));
    }

    @Test
    void rangeWorksWithoutSpacesAroundTheDots() {
        assertTrue(accepts("{#65..#70}", "D"));
    }

    @Test
    void codeSetsCombineWithOtherSetsInASetDefinition() {
        String grm = "\"Start Symbol\" = <S>\n{Mine} = {#65} + {&42 .. &43} - {&43}\nA = {Mine}\n<S> ::= A\n";
        GoldEngine e = GoldEngine.of(new GrammarCompiler().compile(grm, "t.grm").language());
        assertFalse(e.lex("A").hasErrors());
        assertFalse(e.lex("B").hasErrors());
        assertTrue(e.lex("C").hasErrors());
    }
}
