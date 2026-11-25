package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OutlineWorkspaceSymbolsTest {

    private final Map<String, GrammarDocument> open = new LinkedHashMap<>();

    OutlineWorkspaceSymbolsTest() {
        open.put("file:///a.grm", GrammarDocument.of("<Expr> ::= x\nNumber = {Digit}+\n"));
        open.put("file:///b.grm", GrammarDocument.of("<Exprs> ::= <Expr>\n"));
    }

    private List<Object> names(String query) {
        return new OutlineProvider().workspaceSymbols(query, open).stream().map(s -> s.get("name")).toList();
    }

    @Test
    void emptyQueryListsEverythingInAllOpenDocuments() {
        assertEquals(3, names("").size());
    }

    @Test
    void queryMatchesAsACaseInsensitiveSubstring() {
        assertEquals(List.of("<Expr>", "<Exprs>"), names("EXPR"));
    }

    @Test
    void eachResultHasTheLocationInItsOwnDocument() {
        var results = new OutlineProvider().workspaceSymbols("exprs", open);
        assertEquals("file:///b.grm", Json.string(results.get(0), "location", "uri"));
    }

    @Test
    void nothingMatchesAnUnknownName() {
        assertEquals(List.of(), names("zzz"));
    }
}
