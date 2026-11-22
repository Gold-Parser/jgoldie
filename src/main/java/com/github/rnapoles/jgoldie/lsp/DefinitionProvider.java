package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Symbol;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Go to definition and find references for {@code <nonterminals>}, {@code {sets}} and terminals. */
public final class DefinitionProvider {

    /** Every place the name under the cursor is defined (a nonterminal can have several rules); empty if none. */
    public List<Map<String, Object>> definition(GrammarDocument doc, String uri, int offset) {
        Symbol symbol = doc.symbolAt(offset);
        List<Map<String, Object>> locations = new ArrayList<>();
        if (symbol != null) {
            for (Symbol def : doc.definitionsOf(symbol)) {
                locations.add(location(doc, uri, def));
            }
        }
        return locations;
    }

    /** Every definition and use of the name under the cursor, or only the uses. */
    public List<Map<String, Object>> references(GrammarDocument doc, String uri, int offset,
                                                boolean includeDeclaration) {
        Symbol symbol = doc.symbolAt(offset);
        List<Map<String, Object>> locations = new ArrayList<>();
        if (symbol != null) {
            for (Symbol s : doc.occurrencesOf(symbol)) {
                if (includeDeclaration || !s.definition()) {
                    locations.add(location(doc, uri, s));
                }
            }
        }
        return locations;
    }

    private static Map<String, Object> location(GrammarDocument doc, String uri, Symbol s) {
        return Json.obj("uri", uri, "range", doc.positions().range(s.tokenStart(), s.tokenEnd()));
    }
}
