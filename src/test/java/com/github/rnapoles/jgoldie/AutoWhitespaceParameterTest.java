package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import org.junit.jupiter.api.Test;

/** The {@code "Auto Whitespace"} parameter: whether a Whitespace terminal is created when none is defined. */
class AutoWhitespaceParameterTest {

    private static CompilationResult compile(String parameter, String extra) {
        String grm = parameter + "\"Start Symbol\" = <S>\nA = 'a'\n" + extra + "<S> ::= A\n";
        return new GrammarCompiler().compile(grm, "t.grm");
    }

    private static boolean lexes(CompilationResult result, String input) {
        return !GoldEngine.of(result.language()).lex(input).hasErrors();
    }

    @Test
    void isOnByDefaultSoSpacesAreSkipped() {
        assertTrue(lexes(compile("", ""), "a a"));
    }

    @Test
    void falseCreatesNoWhitespaceTerminal() {
        assertFalse(lexes(compile("\"Auto Whitespace\" = False\n", ""), "a a"));
    }

    @Test
    void falseKeepsAWhitespaceTerminalTheGrammarDefines() {
        assertTrue(lexes(compile("\"Auto Whitespace\" = 'False'\n", "Whitespace = {Space}+\n"), "a a"));
    }

    @Test
    void trueIsTheSameAsOmitted() {
        assertTrue(lexes(compile("\"Auto Whitespace\" = True\n", ""), "a a"));
    }

    @Test
    void isNotReportedAsAnUnrecognizedParameter() {
        CompilationResult r = compile("\"Auto Whitespace\" = False\n", "");
        assertTrue(r.diagnostics().reports().stream().noneMatch(d -> d.message().contains("Unrecognized")));
    }

    @Test
    void rejectsAValueThatIsNotTrueOrFalse() {
        GrammarCompileException e = assertThrows(GrammarCompileException.class,
                () -> compile("\"Auto Whitespace\" = maybe\n", ""));
        assertTrue(e.reports().get(0).message().contains("Must be true or false"));
    }
}
