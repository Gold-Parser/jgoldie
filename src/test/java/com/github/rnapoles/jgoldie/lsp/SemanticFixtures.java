package com.github.rnapoles.jgoldie.lsp;

import java.util.ArrayList;
import java.util.List;

/** Decodes semantic token data into lines like {@code 0:1+4 type declaration} for readable assertions. */
final class SemanticFixtures {
    private SemanticFixtures() {}

    static List<String> decode(List<Integer> data) {
        List<String> tokens = new ArrayList<>();
        int line = 0;
        int character = 0;
        for (int i = 0; i + 5 <= data.size(); i += 5) {
            line += data.get(i);
            character = data.get(i) == 0 ? character + data.get(i + 1) : data.get(i + 1);
            StringBuilder sb = new StringBuilder(line + ":" + character + "+" + data.get(i + 2) + " "
                    + HighlightProvider.TOKEN_TYPES.get(data.get(i + 3)));
            for (int bit = 0; bit < HighlightProvider.TOKEN_MODIFIERS.size(); bit++) {
                if ((data.get(i + 4) & (1 << bit)) != 0) {
                    sb.append(' ').append(HighlightProvider.TOKEN_MODIFIERS.get(bit));
                }
            }
            tokens.add(sb.toString());
        }
        return tokens;
    }

    static List<String> highlight(String text) {
        return decode(new HighlightProvider().tokens(GrammarDocument.of(text)));
    }
}
