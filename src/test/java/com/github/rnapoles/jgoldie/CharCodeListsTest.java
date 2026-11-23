package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import org.junit.jupiter.api.Test;

/** Comma-separated lists of character codes inside one set: {@code {&09, &0A, &0D, &020}}. */
class CharCodeListsTest {

    private static GoldEngine engine(String set) {
        String grm = "\"Start Symbol\" = <S>\n{Ws} = " + set + "\nA = {Ws}\n<S> ::= A\n";
        return GoldEngine.of(new GrammarCompiler().compile(grm, "t.grm").language());
    }

    @Test
    void listOfHexCodesIsTheirUnion() {
        GoldEngine e = engine("{&09, &0A, &0D, &020}");
        for (String c : new String[] {"\t", "\n", "\r", " "}) {
            assertFalse(e.lex(c).hasErrors(), c);
        }
        assertTrue(e.lex("x").hasErrors());
    }

    @Test
    void listMayMixDecimalHexAndRanges() {
        GoldEngine e = engine("{#65, &42 .. &43, #68}");
        for (String c : new String[] {"A", "B", "C", "D"}) {
            assertFalse(e.lex(c).hasErrors(), c);
        }
        assertTrue(e.lex("E").hasErrors());
    }

    @Test
    void anEmptyItemIsRejected() {
        assertThrows(GrammarCompileException.class, () -> engine("{&09,, &0A}"));
        assertThrows(GrammarCompileException.class, () -> engine("{&09, }"));
    }

    @Test
    void everyItemOfAListIsRangeChecked() {
        assertThrows(GrammarCompileException.class, () -> engine("{&09, &0}"));
    }

    @Test
    void anItemThatIsNotACodeIsRejected() {
        assertThrows(GrammarCompileException.class, () -> engine("{&09, Letter}"));
    }
}
