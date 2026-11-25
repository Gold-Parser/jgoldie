package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Definition;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The outline of a grammar ({@code textDocument/documentSymbol}) and a search over the open grammars
 * ({@code workspace/symbol}). Every definition is one entry: parameters, sets, terminals and rules.
 *
 * <p><b>Decisions:</b> the outline is flat and in file order, because a grammar has no nesting; a nonterminal
 * with several rule statements has an entry for each, so the outline matches the file. Kinds: parameter is a
 * property, nonterminal a class, set an enum, terminal a constant. {@code detail} is the start of the body, on one
 * line. Workspace search covers the open documents only (there are no imports between {@code .grm} files) and
 * matches the query as a case-insensitive substring of the name.
 */
public final class OutlineProvider {
    private static final int DETAIL_LIMIT = 60;
    private static final int MAX_WORKSPACE_RESULTS = 200;

    public List<Map<String, Object>> documentSymbols(GrammarDocument doc) {
        List<Map<String, Object>> result = new ArrayList<>();
        Positions positions = doc.positions();
        for (Definition d : doc.definitions()) {
            result.add(Json.obj("name", label(d), "detail", detail(d), "kind", kind(d),
                    "range", positions.range(d.start(), d.end()),
                    "selectionRange", positions.range(d.nameStart(), d.nameEnd())));
        }
        return result;
    }

    /** @param documents the open documents by URI, in the order to search them */
    public List<Map<String, Object>> workspaceSymbols(String query, Map<String, GrammarDocument> documents) {
        String needle = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, GrammarDocument> entry : documents.entrySet()) {
            Positions positions = entry.getValue().positions();
            for (Definition d : entry.getValue().definitions()) {
                if (result.size() >= MAX_WORKSPACE_RESULTS) {
                    return result;
                }
                if (d.name().toLowerCase(Locale.ROOT).contains(needle)) {
                    result.add(Json.obj("name", label(d), "kind", kind(d),
                            "location", Json.obj("uri", entry.getKey(), "range", positions.range(d.start(), d.end()))));
                }
            }
        }
        return result;
    }

    /** The name as it is written in a grammar: {@code <Expr>}, {@code {Digit Set}}, {@code Number}, {@code "Name"}. */
    static String label(Definition d) {
        return switch (d.kind()) {
            case NONTERMINAL -> "<" + d.name() + ">";
            case SET -> "{" + d.name() + "}";
            case PARAMETER -> "\"" + d.name() + "\"";
            case TERMINAL -> d.name();
        };
    }

    static int kind(Definition d) {
        return switch (d.kind()) {
            case PARAMETER -> 7; // Property
            case NONTERMINAL -> 5; // Class
            case SET -> 10; // Enum
            case TERMINAL -> 14; // Constant
        };
    }

    static String detail(Definition d) {
        String oneLine = d.body().replaceAll("\\s+", " ");
        return oneLine.length() <= DETAIL_LIMIT ? oneLine : oneLine.substring(0, DETAIL_LIMIT - 1) + "…";
    }
}
