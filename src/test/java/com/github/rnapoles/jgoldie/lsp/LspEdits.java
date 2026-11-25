package com.github.rnapoles.jgoldie.lsp;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Applies LSP text edits to a text, so tests can check the result of a fix instead of the edit's numbers. */
final class LspEdits {
    private LspEdits() {}

    static String apply(String text, List<?> edits) {
        Positions positions = new Positions(text);
        record Edit(int start, int end, String newText) {}
        List<Edit> list = new ArrayList<>();
        for (Object o : edits) {
            Map<String, Object> e = Json.asObject(o);
            int start = positions.offset(Json.integer(e, 0, "range", "start", "line"), Json.integer(e, 0, "range", "start", "character"));
            int end = positions.offset(Json.integer(e, 0, "range", "end", "line"), Json.integer(e, 0, "range", "end", "character"));
            list.add(new Edit(start, end, Json.string(e, "newText")));
        }
        list.sort(Comparator.comparingInt(Edit::start).reversed());
        StringBuilder sb = new StringBuilder(text);
        for (Edit e : list) {
            sb.replace(e.start(), e.end(), e.newText());
        }
        return sb.toString();
    }

    /** The edits of a code action, for the one document of the tests. */
    static List<?> editsOf(Map<String, Object> action) {
        return (List<?>) Json.get(action, "edit", "changes", LspFixtures.URI);
    }
}
