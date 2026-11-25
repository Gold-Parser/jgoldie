package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class OutlineDocumentSymbolsTest {

    private final List<Map<String, Object>> symbols =
            new OutlineProvider().documentSymbols(GrammarDocument.of(LspFixtures.SAMPLE));

    @Test
    void hasOneEntryPerDefinitionInFileOrder() {
        assertEquals(List.of("\"Start Symbol\"", "{Digit Set}", "Number", "<Expr>", "<Term>"),
                symbols.stream().map(s -> s.get("name")).toList());
    }

    @Test
    void usesADifferentKindForEachSortOfDefinition() {
        assertEquals(List.of(7, 10, 14, 5, 5), symbols.stream().map(s -> s.get("kind")).toList());
    }

    @Test
    void detailIsTheBodyOnOneLine() {
        assertEquals("<Expr> '+' <Term> | <Term>", symbols.get(3).get("detail"));
    }

    @Test
    void selectionRangeIsTheNameInsideTheDelimiters() {
        Map<String, Object> expr = symbols.get(3);
        assertEquals(3, Json.get(expr, "selectionRange", "start", "line"));
        assertEquals(1, Json.get(expr, "selectionRange", "start", "character"));
        assertEquals(5, Json.get(expr, "selectionRange", "end", "character"));
    }

    @Test
    void rangeCoversTheWholeRuleIncludingItsAlternatives() {
        assertEquals(4, Json.get(symbols.get(3), "range", "end", "line"));
    }

    @Test
    void longBodiesAreCut() {
        String text = "<A> ::= " + "x ".repeat(100) + "\n";
        String detail = (String) new OutlineProvider().documentSymbols(GrammarDocument.of(text)).get(0).get("detail");
        assertEquals(60, detail.length());
    }
}
