package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.lsp.LspFixtures.Cursor;
import com.github.rnapoles.jgoldie.model.Language;
import java.util.Map;
import java.util.Optional;

/** Helpers for the hover tests. */
final class HoverFixtures {
    private HoverFixtures() {}

    static Language compile(String text) {
        return new GrammarCompiler().compile(text, "t.grm").language();
    }

    /** The hover Markdown at the {@code |} marker of {@code marked}, or null if there is no hover; compiled if it compiles. */
    static String markdownAt(String marked, boolean withCompiled) {
        Cursor c = LspFixtures.cursor(marked);
        Language language = withCompiled ? compile(c.text()) : null;
        Optional<Map<String, Object>> hover = new HoverProvider().hover(GrammarDocument.of(c.text()), c.offset(), language);
        return hover.map(h -> Json.string(h, "contents", "value")).orElse(null);
    }

    static String markdownAt(String marked) {
        return markdownAt(marked, false);
    }
}
