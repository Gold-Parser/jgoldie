package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.template.TemplateEngineRegistry;
import com.github.rnapoles.jgoldie.template.pgt.TemplateHeader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** The templates in a directory, described by their headers: what {@code skeleton --list} shows. */
final class TemplateCatalog {

    /** A template file and what its header says. */
    record Entry(Path file, TemplateHeader header) {}

    /** Each criterion that is not null must match; null means "any". */
    record Filter(String language, String engine, String systemVersion, String fileText) {

        boolean matches(Entry entry) {
            TemplateHeader header = entry.header();
            return (language == null || language.equalsIgnoreCase(header.language()))
                    && (engine == null || engine.equalsIgnoreCase(header.engineName()))
                    && (systemVersion == null || systemVersion.equalsIgnoreCase(header.systemVersion()))
                    && (fileText == null || lower(entry.file().getFileName().toString()).contains(lower(fileText)));
        }
    }

    private static final List<String> COLUMNS = List.of("Language", "Template", "Engine", "Version", "Ext", "File");

    private final Path directory;
    private final List<Entry> entries;

    private TemplateCatalog(Path directory, List<Entry> entries) {
        this.directory = directory;
        this.entries = entries;
    }

    /**
     * Reads the headers of the templates in {@code directory} that the registry can handle and that pass the filter,
     * sorted by language. A template that cannot be read is reported on {@code err} and left out.
     */
    static TemplateCatalog scan(Path directory, TemplateEngineRegistry registry, Filter filter, PrintStream err) {
        if (!Files.isDirectory(directory)) {
            throw new GoldieException("Templates directory '%s' not found".formatted(directory));
        }
        List<Path> files;
        try (Stream<Path> list = Files.list(directory)) {
            files = list.filter(Files::isRegularFile).filter(f -> registry.find(f).isPresent()).toList();
        } catch (IOException e) {
            throw new GoldieException("Cannot read '%s': %s".formatted(directory, e.getMessage()), e);
        }
        List<Entry> entries = files.stream()
                .map(file -> read(file, registry, err))
                .filter(entry -> entry != null && filter.matches(entry))
                .sorted(Comparator.comparing((Entry e) -> lower(e.header().language()))
                        .thenComparing(e -> lower(e.header().templateName()))
                        .thenComparing(e -> lower(e.file().getFileName().toString())))
                .toList();
        return new TemplateCatalog(directory, entries);
    }

    private static Entry read(Path file, TemplateEngineRegistry registry, PrintStream err) {
        try {
            return new Entry(file, registry.require(file).load(file).header());
        } catch (GoldieException | IllegalArgumentException e) {
            err.println(e.getMessage());
            return null;
        }
    }

    boolean isEmpty() {
        return entries.isEmpty();
    }

    /** A table drawn with box characters, followed by a line that counts the templates. */
    String table() {
        List<List<String>> rows = rows();
        int[] widths = COLUMNS.stream().mapToInt(String::length).toArray();
        for (List<String> row : rows) {
            for (int i = 0; i < widths.length; i++) {
                widths[i] = Math.max(widths[i], row.get(i).length());
            }
        }
        String eol = System.lineSeparator();
        StringBuilder sb = new StringBuilder();
        appendBorder(sb, '┌', '┬', '┐', widths);
        appendRow(sb, COLUMNS, widths);
        appendBorder(sb, '├', '┼', '┤', widths);
        rows.forEach(row -> appendRow(sb, row, widths));
        appendBorder(sb, '└', '┴', '┘', widths);
        sb.append(entries.size()).append(entries.size() == 1 ? " template in " : " templates in ")
                .append(directory).append(eol);
        return sb.toString();
    }

    /** A Markdown table. */
    String markdown() {
        StringBuilder sb = new StringBuilder();
        sb.append("| ").append(String.join(" | ", COLUMNS)).append(" |\n");
        sb.append("|").append(" --- |".repeat(COLUMNS.size())).append('\n');
        for (List<String> row : rows()) {
            sb.append("| ").append(String.join(" | ", row.stream().map(c -> c.replace("|", "\\|")).toList())).append(" |\n");
        }
        return sb.toString();
    }

    private List<List<String>> rows() {
        return entries.stream().map(e -> List.of(e.header().language(), e.header().templateName(),
                e.header().engineName(), e.header().systemVersion(), e.header().fileExtension(),
                e.file().getFileName().toString())).toList();
    }

    private static void appendBorder(StringBuilder sb, char left, char middle, char right, int[] widths) {
        sb.append(left);
        for (int i = 0; i < widths.length; i++) {
            sb.append(i == 0 ? "" : String.valueOf(middle)).append("─".repeat(widths[i] + 2));
        }
        sb.append(right).append(System.lineSeparator());
    }

    private static void appendRow(StringBuilder sb, List<String> cells, int[] widths) {
        sb.append('│');
        for (int i = 0; i < cells.size(); i++) {
            sb.append(i == 0 ? "" : "│").append(' ').append(String.format("%-" + widths[i] + "s", cells.get(i))).append(' ');
        }
        sb.append('│').append(System.lineSeparator());
    }

    private static String lower(String text) {
        return text.toLowerCase(Locale.ROOT);
    }
}
