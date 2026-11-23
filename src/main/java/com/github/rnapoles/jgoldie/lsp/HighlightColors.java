package com.github.rnapoles.jgoldie.lsp;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The colour (and optional style) of each {@link HighlightCategory}, read from a Java properties file:
 *
 * <pre>
 * nonterminal = #1565C0
 * comment = #78909C
 * comment.style = italic
 * </pre>
 *
 * <p>A colour is an HTML hex colour: {@code #RGB}, {@code #RRGGBB} or {@code #RRGGBBAA} (the {@code #} may be left
 * out). It is stored as upper-case {@code #RRGGBB} or {@code #RRGGBBAA}. {@code <key>.style} is a list of
 * {@code bold}, {@code italic} and {@code underline} separated by spaces or commas; an empty value means plain.
 *
 * <p><b>Decision:</b> a bad or unknown entry never stops the server: it is reported in {@link #warnings()} and the
 * default for that category is kept. Categories missing from the file also keep their defaults, so a file may list
 * only the colours it wants to change. The file is read as UTF-8.
 */
public final class HighlightColors {
    private static final Pattern HEX = Pattern.compile("#?([0-9A-Fa-f]{3}|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})");
    private static final Set<String> STYLES = Set.of("bold", "italic", "underline");

    /** The look of one category. @param styles a subset of {@code bold, italic, underline}, in that order */
    public record Look(String color, List<String> styles) {}

    private final Map<HighlightCategory, Look> looks;
    private final List<String> warnings;

    private HighlightColors(Map<HighlightCategory, Look> looks, List<String> warnings) {
        this.looks = looks;
        this.warnings = List.copyOf(warnings);
    }

    /** The built-in palette. */
    public static HighlightColors defaults() {
        return new HighlightColors(defaultLooks(), List.of());
    }

    public static HighlightColors load(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return parse(reader);
        }
    }

    public static HighlightColors parse(Reader reader) throws IOException {
        Properties props = new Properties();
        props.load(reader);
        Map<HighlightCategory, Look> looks = defaultLooks();
        List<String> warnings = new ArrayList<>();
        for (String name : new java.util.TreeSet<>(props.stringPropertyNames())) {
            String value = props.getProperty(name).strip();
            boolean style = name.toLowerCase(Locale.ROOT).endsWith(".style");
            String keyName = style ? name.substring(0, name.length() - ".style".length()) : name;
            HighlightCategory category = HighlightCategory.byKey(keyName).orElse(null);
            if (category == null) {
                warnings.add("Unknown entry '" + name + "' (categories: " + categoryNames() + ")");
                continue;
            }
            Look current = looks.get(category);
            if (style) {
                List<String> styles = parseStyles(value);
                if (styles == null) {
                    warnings.add("Bad style '" + value + "' for '" + name + "' (use bold, italic, underline)");
                } else {
                    looks.put(category, new Look(current.color(), styles));
                }
            } else {
                String color = normalize(value);
                if (color == null) {
                    warnings.add("Bad colour '" + value + "' for '" + name + "' (use #RGB, #RRGGBB or #RRGGBBAA)");
                } else {
                    looks.put(category, new Look(color, current.styles()));
                }
            }
        }
        return new HighlightColors(looks, warnings);
    }

    /** {@code #RGB}, {@code #RRGGBB} or {@code #RRGGBBAA} (with or without {@code #}) as upper-case long form; null if invalid. */
    public static String normalize(String text) {
        var m = HEX.matcher(text.strip());
        if (!m.matches()) {
            return null;
        }
        String digits = m.group(1).toUpperCase(Locale.ROOT);
        if (digits.length() == 3) {
            StringBuilder sb = new StringBuilder();
            for (char c : digits.toCharArray()) {
                sb.append(c).append(c);
            }
            digits = sb.toString();
        }
        return "#" + digits;
    }

    private static List<String> parseStyles(String value) {
        Set<String> given = new LinkedHashSet<>();
        for (String part : value.toLowerCase(Locale.ROOT).split("[\\s,]+")) {
            if (part.isEmpty()) {
                continue;
            }
            if (!STYLES.contains(part)) {
                return null;
            }
            given.add(part);
        }
        List<String> ordered = new ArrayList<>();
        for (String s : List.of("bold", "italic", "underline")) {
            if (given.contains(s)) {
                ordered.add(s);
            }
        }
        return ordered;
    }

    private static Map<HighlightCategory, Look> defaultLooks() {
        Map<HighlightCategory, Look> looks = new EnumMap<>(HighlightCategory.class);
        for (HighlightCategory c : HighlightCategory.values()) {
            looks.put(c, new Look(c.defaultColor(), parseStyles(c.defaultStyle())));
        }
        return looks;
    }

    private static String categoryNames() {
        List<String> names = new ArrayList<>();
        for (HighlightCategory c : HighlightCategory.values()) {
            names.add(c.key());
        }
        return String.join(", ", names);
    }

    public Look look(HighlightCategory category) {
        return looks.get(category);
    }

    /** Problems found while reading the file; empty for {@link #defaults()}. */
    public List<String> warnings() {
        return warnings;
    }
}
