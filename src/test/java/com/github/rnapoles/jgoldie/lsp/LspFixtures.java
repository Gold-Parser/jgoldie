package com.github.rnapoles.jgoldie.lsp;

import java.util.List;
import java.util.Map;

/** Shared helpers for the language server tests: a sample grammar and a {@code |} cursor marker. */
final class LspFixtures {
    private LspFixtures() {}

    static final String URI = "file:///test.grm";

    /** Small valid grammar used by most tests. */
    static final String SAMPLE = """
            "Start Symbol" = <Expr>
            {Digit Set} = {Digit}
            Number = {Digit Set}+
            <Expr> ::= <Expr> '+' <Term>
                     | <Term>
            <Term> ::= Number
            """;

    /** Text with the cursor position, found from a {@code |} marker that is removed from the text. */
    record Cursor(String text, int offset) {}

    static Cursor cursor(String marked) {
        return cursor(marked, '|');
    }

    /** Like {@link #cursor(String)} with another marker, for text in which {@code |} is part of the grammar. */
    static Cursor cursor(String marked, char marker) {
        int offset = marked.indexOf(marker);
        if (offset < 0) {
            throw new IllegalArgumentException("no " + marker + " marker");
        }
        return new Cursor(marked.substring(0, offset) + marked.substring(offset + 1), offset);
    }

    static GrammarDocument analyse(Cursor c) {
        return GrammarDocument.of(c.text());
    }

    @SuppressWarnings("unchecked")
    static List<String> labels(Map<String, Object> completion) {
        return ((List<Map<String, Object>>) completion.get("items")).stream().map(i -> (String) i.get("label")).toList();
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> itemNamed(Map<String, Object> completion, String label) {
        return ((List<Map<String, Object>>) completion.get("items")).stream()
                .filter(i -> label.equals(i.get("label"))).findFirst().orElseThrow();
    }

    static String newText(Map<String, Object> item) {
        return (String) Json.get(item, "textEdit", "newText");
    }
}
