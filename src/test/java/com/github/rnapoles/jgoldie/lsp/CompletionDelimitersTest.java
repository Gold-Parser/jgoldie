package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.lsp.LspFixtures.Cursor;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CompletionDelimitersTest {

    private final CompletionProvider provider = new CompletionProvider();

    private Map<String, Object> at(String marked) {
        Cursor c = LspFixtures.cursor(marked);
        return provider.complete(LspFixtures.analyse(c), c.offset());
    }

    @Test
    void afterAngleBracketOffersNonterminalsWithoutBrackets() {
        List<String> labels = LspFixtures.labels(at("<A> ::= x\n<B> ::= <|\n"));
        assertTrue(labels.containsAll(List.of("A", "B")), labels.toString());
    }

    @Test
    void addsTheClosingBracketWhenMissing() {
        assertEquals("A>", LspFixtures.newText(LspFixtures.itemNamed(at("<A> ::= x\n<B> ::= <|\n"), "A")));
    }

    @Test
    void doesNotDuplicateAnExistingClosingBracket() {
        assertEquals("A", LspFixtures.newText(LspFixtures.itemNamed(at("<A> ::= x\n<B> ::= <|>\n"), "A")));
    }

    @Test
    void afterBraceOffersDefinedAndBuiltInSets() {
        List<String> labels = LspFixtures.labels(at("{Mine} = {Digit}\nN = {|\n"));
        assertTrue(labels.contains("Mine") && labels.contains("Letter"), labels.toString());
    }

    @Test
    void afterQuoteAtLineStartOffersParameterNames() {
        List<String> labels = LspFixtures.labels(at("\"|\n"));
        assertTrue(labels.contains("Start Symbol") && labels.contains("Case Sensitive"), labels.toString());
    }

    @Test
    void offersNothingInsideAComment() {
        assertTrue(LspFixtures.labels(at("<A> ::= x\n! see <|\n")).isEmpty());
    }

    @Test
    void offersNothingInsideAQuotedLiteral() {
        assertTrue(LspFixtures.labels(at("<A> ::= '<|'\n")).isEmpty());
    }

    @Test
    void offersNothingInsideASetLiteral() {
        assertTrue(LspFixtures.labels(at("N = [ab<|]\n")).isEmpty());
    }
}
