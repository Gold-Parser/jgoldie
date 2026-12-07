package com.github.rnapoles.jgoldie.template.pebble;

import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.pgt.CaseStyle;
import com.github.rnapoles.jgoldie.template.pgt.IdCase;
import com.github.rnapoles.jgoldie.template.pgt.IdentifierGenerator;
import com.github.rnapoles.jgoldie.template.pgt.IdentifierSettings;
import com.github.rnapoles.jgoldie.template.pgt.Identifiers;
import com.github.rnapoles.jgoldie.template.pgt.JavaEscape;
import io.pebbletemplates.pebble.extension.AbstractExtension;
import io.pebbletemplates.pebble.extension.Filter;
import io.pebbletemplates.pebble.template.EvaluationContext;
import io.pebbletemplates.pebble.template.PebbleTemplate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Adds to Pebble what templates for a grammar need.
 *
 * <p>Filters (one per {@link CaseStyle}): {@code ProperCase}, {@code Uppercase}, {@code Lowercase},
 * {@code PascalCase}, {@code CamelCase}, {@code KebabCase}, {@code KebabUpperCase}, {@code SnakeCase} and
 * {@code SnakeUpperCase}; and {@code EscapeJava}, which makes text safe inside a Java string literal or comment
 * ({@link JavaEscape}).
 *
 * <p>Functions:
 * <ul>
 *   <li>{@code identifiers(idCase, separator, symbolPrefix, rulePrefix)}: the identifiers a {@code .pgt} template would
 *       generate with those settings, as {@code symbols}, {@code symbolsPadded}, {@code rules} and {@code rulesPadded}
 *       lists indexed like the model's {@code symbols} and {@code rules}. {@code idCase} is
 *       {@code ProperCase}, {@code Uppercase}, {@code Lowercase} or {@code None}.
 *   <li>{@code rangeList(charSetIndex, rangeChars, delimiter)}: the characters of a set as numbers, where runs of consecutive
 *       characters are written {@code first..last}.
 * </ul>
 */
final class GoldieExtension extends AbstractExtension {
    private final Language language;
    private final Map<IdentifierSettings, Map<String, Object>> identifierCache = new ConcurrentHashMap<>();

    GoldieExtension(Language language) {
        this.language = language;
    }

    @Override
    public Map<String, Filter> getFilters() {
        Map<String, Filter> filters = new LinkedHashMap<>();
        for (CaseStyle style : CaseStyle.values()) {
            filters.put(style.filterName(), new TextFilter(style::apply));
        }
        filters.put("EscapeJava", new TextFilter(JavaEscape::apply));
        return filters;
    }

    @Override
    public Map<String, io.pebbletemplates.pebble.extension.Function> getFunctions() {
        Map<String, io.pebbletemplates.pebble.extension.Function> functions = new LinkedHashMap<>();
        functions.put("identifiers", new IdentifiersFunction());
        functions.put("rangeList", new RangeListFunction());
        return functions;
    }

    private static String text(Object argument, String name) {
        if (argument == null) {
            throw new IllegalArgumentException("Missing argument '" + name + "'");
        }
        return argument.toString();
    }

    private final class IdentifiersFunction implements io.pebbletemplates.pebble.extension.Function {
        @Override
        public List<String> getArgumentNames() {
            return List.of("idCase", "separator", "symbolPrefix", "rulePrefix", "useRuleBody");
        }

        @Override
        public Object execute(Map<String, Object> args, PebbleTemplate self, EvaluationContext context, int lineNumber) {
            IdentifierSettings settings = new IdentifierSettings(
                    IdCase.parse(text(args.get("idCase"), "idCase")),
                    text(args.get("separator"), "separator"),
                    text(args.get("symbolPrefix"), "symbolPrefix"),
                    text(args.get("rulePrefix"), "rulePrefix"),
                    args.get("useRuleBody") == null || !"false".equalsIgnoreCase(args.get("useRuleBody").toString()));
            return identifierCache.computeIfAbsent(settings, this::build);
        }

        private Map<String, Object> build(IdentifierSettings settings) {
            Identifiers ids = IdentifierGenerator.generate(language, settings);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("symbols", ids.symbols());
            result.put("symbolsPadded", padded(ids.symbols(), ids.longestSymbol()));
            result.put("rules", ids.rules());
            result.put("rulesPadded", padded(ids.rules(), ids.longestRule()));
            return result;
        }

        private List<String> padded(List<String> identifiers, int width) {
            List<String> padded = new ArrayList<>(identifiers.size());
            for (String id : identifiers) {
                padded.add(id.length() >= width ? id : id + " ".repeat(width - id.length()));
            }
            return padded;
        }
    }

    private final class RangeListFunction implements io.pebbletemplates.pebble.extension.Function {
        @Override
        public List<String> getArgumentNames() {
            return List.of("charSetIndex", "rangeChars", "delimiter");
        }

        @Override
        public Object execute(Map<String, Object> args, PebbleTemplate self, EvaluationContext context, int lineNumber) {
            Object index = args.get("charSetIndex");
            if (!(index instanceof Number number)) {
                throw new IllegalArgumentException("charSetIndex must be a number");
            }
            String rangeChars = text(args.get("rangeChars"), "rangeChars");
            String delimiter = text(args.get("delimiter"), "delimiter");

            List<String> parts = new ArrayList<>();
            for (CharSet.Range range : language.charSet(number.intValue()).ranges()) {
                parts.add(range.start() == range.end()
                        ? Integer.toString(range.start())
                        : range.start() + rangeChars + range.end());
            }
            return String.join(delimiter + " ", parts);
        }
    }
}
