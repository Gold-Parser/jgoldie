package com.github.rnapoles.jgoldie.template.pebble;

import com.github.rnapoles.jgoldie.template.pgt.CaseStyle;
import io.pebbletemplates.pebble.error.PebbleException;
import io.pebbletemplates.pebble.extension.Filter;
import io.pebbletemplates.pebble.template.EvaluationContext;
import io.pebbletemplates.pebble.template.PebbleTemplate;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * A Pebble filter that re-capitalises text in one {@link CaseStyle}, for example {@code {{ rule.nonterminal | PascalCase }}}.
 * A list (such as {@code symbol.words}) is treated as the words of the text, separated by spaces.
 */
final class CaseFilter implements Filter {
    private final CaseStyle style;

    CaseFilter(CaseStyle style) {
        this.style = style;
    }

    @Override
    public List<String> getArgumentNames() {
        return null; // the filters take no arguments
    }

    @Override
    public Object apply(Object input, Map<String, Object> args, PebbleTemplate self, EvaluationContext context,
                        int lineNumber) throws PebbleException {
        if (input == null) {
            return null;
        }
        return style.apply(textOf(input));
    }

    private static String textOf(Object input) {
        if (input instanceof Iterable<?> items) {
            StringJoiner joined = new StringJoiner(" ");
            items.forEach(item -> joined.add(String.valueOf(item)));
            return joined.toString();
        }
        return String.valueOf(input);
    }
}
