package com.github.rnapoles.jgoldie.template.pebble;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.template.Template;
import com.github.rnapoles.jgoldie.template.pgt.TemplateEncoding;
import com.github.rnapoles.jgoldie.template.pgt.TemplateHeader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A Pebble template together with the descriptive fields of a GOLD program template.
 *
 * <p>Those fields are written as comment lines at the very start of the file, which Pebble itself would ignore:
 * <pre>
 * {# @template-name: C# - Calitha Engine #}
 * {# @language: C# #}
 * {# @file-extension: cs #}
 * </pre>
 * The recognised names are {@code template-name}, {@code language}, {@code engine-name}, {@code system-version},
 * {@code author}, {@code file-extension} and {@code notes} (which may be repeated, one line each). Four more are
 * informative: {@code id-case}, {@code id-separator}, {@code symbol-prefix} and {@code rule-prefix} (the identifier
 * settings of the {@code .pgt} template a converted template came from) and {@code converted-from} (its file name);
 * {@code skeleton --info} shows them. The lines are removed from {@link #text()} before the template is compiled.
 */
public final class PebbleTemplateSource implements Template {
    private static final Pattern DIRECTIVE = Pattern.compile("^\\{#\\s*@([A-Za-z-]+)\\s*:\\s?(.*?)\\s*#}\\s*$");

    /** The directives that {@link #settings()} reports, by the label shown for them. */
    private static final Map<String, String> SETTING_LABELS = new LinkedHashMap<>();

    static {
        SETTING_LABELS.put("id-case", "ID case");
        SETTING_LABELS.put("id-separator", "ID separator");
        SETTING_LABELS.put("symbol-prefix", "Symbol prefix");
        SETTING_LABELS.put("rule-prefix", "Rule prefix");
        SETTING_LABELS.put("converted-from", "Converted from");
    }

    private final String name;
    private final String text;
    private final TemplateHeader info;
    private final List<String> warnings;
    private final Map<String, String> settings;

    private PebbleTemplateSource(String name, String text, TemplateHeader info, Map<String, String> settings,
                                 List<String> warnings) {
        this.settings = settings;
        this.name = name;
        this.text = text;
        this.info = info;
        this.warnings = List.copyOf(warnings);
    }

    /** Where the template came from (for messages). */
    public String name() { return name; }

    /** The template text to compile, without the leading directive lines. */
    public String text() { return text; }

    /** The descriptive fields; empty strings for those the template does not give. */
    public TemplateHeader info() { return info; }

    @Override public TemplateHeader header() { return info; }

    @Override public List<String> warnings() { return warnings; }

    /** The identifier settings and origin recorded by the directives, in display order, for those the template gives. */
    @Override public Map<String, String> settings() { return settings; }

    /** Reads a template file (UTF-8, or Windows-1252 if it is not valid UTF-8). */
    public static PebbleTemplateSource load(Path file) {
        try {
            return parse(TemplateEncoding.decode(Files.readAllBytes(file)), file.toString());
        } catch (IOException e) {
            throw new GoldieException("Cannot read template '%s': %s".formatted(file, e.getMessage()), e);
        }
    }

    public static PebbleTemplateSource parse(String text, String name) {
        List<String> warnings = new ArrayList<>();
        String templateName = "";
        String language = "";
        String engineName = "";
        String systemVersion = "";
        String author = "";
        String fileExtension = "";
        List<String> notes = new ArrayList<>();
        Map<String, String> given = new HashMap<>();

        int position = 0;
        int lineNumber = 0;
        while (position < text.length()) {
            int end = endOfLine(text, position);
            Matcher directive = DIRECTIVE.matcher(text.substring(position, end));
            if (!directive.matches()) {
                break;
            }
            lineNumber++;
            String value = directive.group(2);
            switch (directive.group(1).toLowerCase(Locale.ROOT)) {
                case "template-name" -> templateName = value;
                case "language" -> language = value;
                case "engine-name" -> engineName = value;
                case "system-version" -> systemVersion = value;
                case "author" -> author = value;
                case "file-extension" -> fileExtension = value.startsWith(".") ? value.substring(1) : value;
                case "notes" -> notes.add(value);
                case "id-case", "id-separator", "symbol-prefix", "rule-prefix", "converted-from" ->
                        given.put(directive.group(1).toLowerCase(Locale.ROOT), value);
                default -> warnings.add("%s(%d): unknown directive '@%s' is ignored"
                        .formatted(name, lineNumber, directive.group(1)));
            }
            position = startOfNextLine(text, end);
        }
        TemplateHeader info = new TemplateHeader(templateName, language, engineName, systemVersion, author,
                fileExtension, String.join("\n", notes));
        Map<String, String> settings = new LinkedHashMap<>();
        for (Map.Entry<String, String> label : SETTING_LABELS.entrySet()) {
            String value = given.get(label.getKey());
            if (value != null) {
                boolean quoted = label.getKey().endsWith("separator") || label.getKey().endsWith("prefix");
                settings.put(label.getValue(), quoted ? "'" + value + "'" : value);
            }
        }
        return new PebbleTemplateSource(name, text.substring(position), info, settings, warnings);
    }

    private static int endOfLine(String text, int from) {
        int i = from;
        while (i < text.length() && text.charAt(i) != '\n' && text.charAt(i) != '\r') {
            i++;
        }
        return i;
    }

    private static int startOfNextLine(String text, int endOfLine) {
        int i = endOfLine;
        if (i < text.length() && text.charAt(i) == '\r') {
            i++;
        }
        if (i < text.length() && text.charAt(i) == '\n') {
            i++;
        }
        return i;
    }
}
