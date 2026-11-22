package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.lsp.LspFixtures.Cursor;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CompletionSnippetsTest {

    private final CompletionProvider provider = new CompletionProvider();

    private Map<String, Object> at(String marked) {
        Cursor c = LspFixtures.cursor(marked);
        return provider.complete(LspFixtures.analyse(c), c.offset());
    }

    @Test
    void emptyLineOffersDefinitionSnippets() {
        List<String> l = LspFixtures.labels(at("<A> ::= x\n|"));
        assertTrue(l.containsAll(List.of("rule", "set", "terminal", "\"Start Symbol\"")), l.toString());
    }

    @Test
    void snippetsUseTheSnippetFormat() {
        assertEquals(2, LspFixtures.itemNamed(at("|"), "rule").get("insertTextFormat"));
    }

    @Test
    void ruleSnippetHasANameAndBodyPlaceholder() {
        assertEquals("<${1:Name}> ::= ${2}", LspFixtures.newText(LspFixtures.itemNamed(at("|"), "rule")));
    }

    @Test
    void midLineAfterACompleteDefinitionOffersNoSnippets() {
        assertTrue(!LspFixtures.labels(at("N = {Digit}+ |\n")).contains("rule"));
    }
}
