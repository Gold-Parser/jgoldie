package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.exception.UnexpectedTokenException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.token.TerminalToken;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ExpectedTokensTest {
    private final GoldEngine calc = GoldEngine.fromCgt(TestLanguages.lang("calc.cgt"));

    private static UnexpectedTokenException failure(GoldEngine engine, String source) {
        return assertThrows(UnexpectedTokenException.class, () -> engine.parse(source, "f"));
    }

    @Test
    void theMessageSaysWhatWouldHaveBeenAccepted() {
        UnexpectedTokenException e = failure(calc, "10 + / 20");
        assertEquals("f(1:6): Unexpected /: '/'. Expected: '(', '-', Number", e.getMessage());
        assertEquals(List.of("'('", "'-'", "Number"), e.expected());
    }

    @Test
    void terminalsAreDescribedTheWayTheGrammarWritesThem() {
        UnexpectedTokenException e = failure(calc, "1 2");
        assertEquals(List.of("')'", "'*'", "'+'", "'-'", "'/'", "end of input"), e.expected());
        assertEquals("end of input", e.expected().get(e.expected().size() - 1));
    }

    @Test
    void anUnexpectedEndOfInputIsAlsoExplained() {
        UnexpectedTokenException e = failure(calc, "1 +");
        assertEquals("EOF", e.token().name());
        assertEquals("f(1:4): Unexpected EOF: ''. Expected: '(', '-', Number", e.getMessage());
    }

    @Test
    void theParserReportsWhatIsValidWhereTheErrorIsDetected() {
        assertEquals(List.of("')'", "'+'", "'-'"), failure(calc, "(1 + 2").expected());
        assertEquals(List.of("'('", "'-'", "Number"), failure(calc, ")").expected());
    }

    @Test
    void everythingListedIsAcceptedAndSomethingUnlistedIsNot() {
        String prefix = "10 + ";
        assertEquals("EOF", failure(calc, prefix + "-").token().name());
        assertEquals("EOF", failure(calc, prefix + "(").token().name());
        assertEquals("Number", calc.parse(prefix + "1").root().lastLeaf().name());
        assertEquals("*", failure(calc, prefix + "*").token().name());
    }

    @Test
    void longListsAreShortenedInTheMessageButNotInTheAccessor() {
        String alternatives = IntStream.rangeClosed(1, 16).mapToObj(i -> "'k" + i + "'").collect(Collectors.joining(" | "));
        Language language = new GrammarCompiler()
                .compile("\"Start Symbol\" = <S>\nBad = 'zzz'\n<S> ::= " + alternatives + "\n", "t.grm").language();

        UnexpectedTokenException e = failure(GoldEngine.of(language), "zzz");

        assertEquals(16, e.expected().size());
        String listed = e.getMessage().substring(e.getMessage().indexOf("Expected: ") + "Expected: ".length());
        assertEquals(11, listed.split(", ").length, "ten are named, then a summary: " + listed);
        assertTrue(listed.endsWith(", ... (6 more)"), listed);
        assertTrue(listed.startsWith(String.join(", ", e.expected().subList(0, 10))), listed);
    }

    @Test
    void messagesFromCodeWithoutAnExpectedListAreUnchanged() {
        TerminalToken token = (TerminalToken) calc.lex("x").tokens().get(0);
        assertEquals("(1:1): Unexpected Error: 'x'", new UnexpectedTokenException(token).getMessage().replaceFirst("^[^(]*", ""));
        assertTrue(new UnexpectedTokenException(token).expected().isEmpty());
    }

    @Test
    void theExceptionOffersAnImmutableCopy() {
        TerminalToken token = (TerminalToken) calc.lex("x").tokens().get(0);
        List<String> mutable = new ArrayList<>(List.of("a", "b"));
        UnexpectedTokenException e = new UnexpectedTokenException(token, mutable);
        mutable.add("c");
        assertEquals(List.of("a", "b"), e.expected());
        assertThrows(UnsupportedOperationException.class, () -> e.expected().add("d"));
    }

    @Test
    void listsComeFromTheStateOfTheRealGrammarLanguage() {
        GoldEngine grm = GoldEngine.fromCgt(TestLanguages.lang("grm.cgt"));
        UnexpectedTokenException e = failure(grm, "= 'x'\n");
        assertEquals(List.of("Newline", "Nonterminal", "ParameterName", "SetName", "Terminal"), e.expected());
    }
}
