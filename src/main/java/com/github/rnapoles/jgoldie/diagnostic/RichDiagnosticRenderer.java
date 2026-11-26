package com.github.rnapoles.jgoldie.diagnostic;

import com.github.rnapoles.jgoldie.token.SourceSpan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Shows a diagnostic with an excerpt of the source and underlines, in the style of the Rust compiler:
 *
 * <pre>
 * error: expected `;`, found `println`
 *  --&gt; src/main.rs:7:25
 *   |
 * 7 |     let f = Foo { x: y }
 *   |                         ^ help: add `;` here
 * 8 |
 * 9 |     println!("{}", f.x);
 *   |     ------- unexpected token
 * </pre>
 *
 * <p>The main label is underlined with {@code ^}, secondary labels with {@code -}. When the parser can name a
 * single token whose insertion would let parsing go on, the main label is a zero-width mark where it belongs (the
 * end of the previous token) and the unexpected token is the secondary label; a suggestion to delete a token is
 * shown under the diagram as {@code = help: remove `x`}. Tabs are shown as four spaces. No colours are used, so
 * the output is the same on every terminal and in log files.
 */
public final class RichDiagnosticRenderer implements DiagnosticRenderer {
    private static final int TAB_WIDTH = 4;
    /** Lines between two labelled lines are shown when there are at most this many of them. */
    private static final int MAX_GAP_SHOWN = 2;

    private record Label(SourceSpan span, String message, boolean primary) {}

    private final List<String> lines;
    private final int expectedLimit;
    private final boolean showSummary;

    /** @param source the text the diagnostics' positions refer to */
    public RichDiagnosticRenderer(String source) {
        this(source, TextDiagnosticRenderer.DEFAULT_EXPECTED_LIMIT);
    }

    /** @param expectedLimit the most expected tokens to name; 0 or less names all of them */
    public RichDiagnosticRenderer(String source, int expectedLimit) {
        this(splitLines(source), expectedLimit, true);
    }

    private RichDiagnosticRenderer(List<String> lines, int expectedLimit, boolean showSummary) {
        this.lines = lines;
        this.expectedLimit = expectedLimit;
        this.showSummary = showSummary;
    }

    /** A renderer that leaves out the closing {@code error: aborting due to N previous errors} line of a report. */
    public RichDiagnosticRenderer withoutSummary() {
        return new RichDiagnosticRenderer(lines, expectedLimit, false);
    }

    @Override
    public String render(Diagnostic d) {
        String[] parts = d.kind() == Diagnostic.Kind.GRAMMAR ? d.message().split("\\R") : new String[0];
        if (d.kind() == Diagnostic.Kind.GRAMMAR && (d.span().line() != d.span().endLine() || d.span().line() < 1)) {
            return renderWithoutExcerpt(d);
        }
        List<Label> labels = labelsOf(d);
        int maxLine = labels.stream().mapToInt(l -> l.span().line()).max().orElse(1);
        int width = Integer.toString(Math.max(maxLine, 1)).length();
        String pad = " ".repeat(width);

        StringBuilder sb = new StringBuilder();
        sb.append(d.severity().label()).append(": ").append(parts.length > 0 ? parts[0].stripTrailing() : Messages.headline(d, expectedLimit))
                .append('\n');
        SourceSpan main = labels.stream().filter(Label::primary).findFirst().orElse(labels.get(0)).span();
        sb.append(pad).append("--> ").append(d.file()).append(':').append(main.line()).append(':')
                .append(main.column()).append('\n');
        sb.append(pad).append(" |\n");

        List<Label> sorted = new ArrayList<>(labels);
        sorted.sort(Comparator.comparingInt((Label l) -> l.span().line()).thenComparingInt(l -> l.span().column()));
        int shown = 0;
        int index = 0;
        while (index < sorted.size()) {
            int line = sorted.get(index).span().line();
            List<Label> onLine = new ArrayList<>();
            while (index < sorted.size() && sorted.get(index).span().line() == line) {
                onLine.add(sorted.get(index++));
            }
            if (shown > 0) {
                int gap = line - shown - 1;
                if (gap > MAX_GAP_SHOWN) {
                    sb.append("...\n");
                } else {
                    for (int between = shown + 1; between < line; between++) {
                        appendSourceLine(sb, between, width);
                    }
                }
            }
            appendSourceLine(sb, line, width);
            appendMarks(sb, onLine, line, pad);
            shown = line;
        }

        if (parts.length > 1) {
            appendNotes(sb, parts, pad);
        }
        Diagnostic.Suggestion s = d.suggestion();
        if (s != null && labels.stream().noneMatch(l -> l.message().startsWith("help: "))) {
            sb.append(pad).append(" |\n");
            sb.append(pad).append(" = help: ").append(s.describe()).append('\n');
        }
        return sb.toString();
    }

    @Override
    public String render(List<Diagnostic> diagnostics) {
        StringBuilder sb = new StringBuilder();
        for (Diagnostic diagnostic : diagnostics) {
            sb.append(render(diagnostic)).append('\n');
        }
        long errors = diagnostics.stream().filter(Diagnostic::isError).count();
        if (errors > 0 && showSummary) {
            sb.append("error: aborting due to ").append(errors == 1 ? "1 previous error" : errors + " previous errors")
                    .append('\n');
        }
        return sb.toString();
    }

    /**
     * A problem that belongs to a whole grammar (such as a conflict) has no place to underline. The first line of the
     * message is the headline and the rest is shown as notes.
     */
    private String renderWithoutExcerpt(Diagnostic d) {
        String[] parts = d.message().split("\\R");
        StringBuilder sb = new StringBuilder();
        sb.append(d.severity().label()).append(": ").append(parts[0].stripTrailing()).append('\n');
        sb.append(" --> ").append(d.file());
        if (d.span().line() >= 1) {
            sb.append(':').append(d.span().line()).append(':').append(d.span().column());
        }
        sb.append('\n');
        if (parts.length > 1) {
            sb.append("  |\n");
            appendNotes(sb, parts, "");
        }
        return sb.toString();
    }

    /** Lines 1.. of {@code parts} as {@code = note:} lines, keeping their indentation relative to the least indented. */
    private static void appendNotes(StringBuilder sb, String[] parts, String pad) {
        int common = Integer.MAX_VALUE;
        for (int i = 1; i < parts.length; i++) {
            String line = parts[i].stripTrailing();
            if (!line.isEmpty()) {
                common = Math.min(common, line.length() - line.stripLeading().length());
            }
        }
        if (!pad.isEmpty()) {
            sb.append(pad).append(" |\n");
        }
        for (int i = 1; i < parts.length; i++) {
            String line = parts[i].stripTrailing();
            String shown = line.isEmpty() ? "" : line.substring(Math.min(common, line.length()));
            sb.append(pad).append(pad.isEmpty() ? "  = " : " = ").append(i == 1 ? "note: " : "      ")
                    .append(shown).append('\n');
        }
    }

    // ---- what to underline ------------------------------------------------------------------------

    private List<Label> labelsOf(Diagnostic d) {
        String what = switch (d.kind()) {
            case INVALID_TOKEN -> "invalid token";
            case UNEXPECTED_EOF -> "unexpected end of input";
            case UNTERMINATED -> "unterminated";
            case UNEXPECTED_TOKEN -> "unexpected token";
            case GRAMMAR -> "";
            case UNUSED_TERMINAL -> "never used";
            case UNREACHABLE_NONTERMINAL -> "unreachable";
            case NON_PRODUCTIVE_NONTERMINAL -> "derives nothing";
            case LEFT_RECURSION -> "left-recursive";
            case UNREDUCED_RULE -> "never reduced";
            case CONFLICT -> "conflict";
        };
        Diagnostic.Suggestion s = d.suggestion();
        boolean insertAway = s != null && s.action() == Diagnostic.Suggestion.Action.INSERT
                && s.at().offset() != d.span().offset();
        List<Label> labels = new ArrayList<>();
        if (insertAway) {
            labels.add(new Label(s.at(), "help: " + s.describe(), true));
            if (d.kind() != Diagnostic.Kind.UNEXPECTED_EOF) {
                labels.add(new Label(d.span(), what, false));
            }
        } else {
            labels.add(new Label(d.span(), what, true));
        }
        return labels;
    }

    // ---- drawing ------------------------------------------------------------------------------------

    private void appendSourceLine(StringBuilder sb, int line, int width) {
        String text = expandTabs(lineText(line)).stripTrailing();
        sb.append(String.format("%" + width + "d |", line));
        if (!text.isEmpty()) {
            sb.append(' ').append(text);
        }
        sb.append('\n');
    }

    private void appendMarks(StringBuilder sb, List<Label> onLine, int line, String pad) {
        String text = lineText(line);
        char[] marks = new char[0];
        List<int[]> starts = new ArrayList<>(); // display start column per label, in the order of onLine
        for (Label label : onLine) {
            int from = displayColumn(text, label.span().column() - 1);
            int toColumn = label.span().endLine() == line ? label.span().endColumn() - 1 : text.length();
            int to = Math.max(displayColumn(text, toColumn), from + 1);
            if (marks.length < to) {
                char[] grown = new char[to];
                java.util.Arrays.fill(grown, ' ');
                System.arraycopy(marks, 0, grown, 0, marks.length);
                marks = grown;
            }
            java.util.Arrays.fill(marks, from, to, label.primary() ? '^' : '-');
            starts.add(new int[] {from, to});
        }
        Label last = onLine.get(onLine.size() - 1);
        String row = new String(marks);
        sb.append(pad).append(" | ").append(row);
        if (!last.message().isEmpty()) {
            sb.append(' ').append(last.message());
        }
        sb.append('\n');

        List<Integer> pending = new ArrayList<>();
        for (int i = 0; i < onLine.size() - 1; i++) {
            pending.add(i);
        }
        if (pending.isEmpty()) {
            return;
        }
        appendConnectorRow(sb, pad, starts, pending, pending.size());
        for (int k = pending.size() - 1; k >= 0; k--) {
            int label = pending.get(k);
            StringBuilder out = new StringBuilder();
            for (int j = 0; j < k; j++) {
                setAt(out, starts.get(pending.get(j))[0], "|");
            }
            setAt(out, starts.get(label)[0], onLine.get(label).message());
            sb.append(pad).append(" | ").append(out).append('\n');
        }
    }

    private static void appendConnectorRow(StringBuilder sb, String pad, List<int[]> starts, List<Integer> pending, int count) {
        StringBuilder out = new StringBuilder();
        for (int j = 0; j < count; j++) {
            setAt(out, starts.get(pending.get(j))[0], "|");
        }
        sb.append(pad).append(" | ").append(out).append('\n');
    }

    private static void setAt(StringBuilder out, int column, String text) {
        while (out.length() < column) {
            out.append(' ');
        }
        out.replace(column, Math.min(out.length(), column + text.length()), "");
        out.insert(column, text);
    }

    // ---- source text ----------------------------------------------------------------------------------

    private String lineText(int line) {
        return line >= 1 && line <= lines.size() ? lines.get(line - 1) : "";
    }

    private static String expandTabs(String text) {
        return text.replace("\t", " ".repeat(TAB_WIDTH));
    }

    /** The display column (0-based) of the character at 0-based index {@code charIndex}, tabs being four wide. */
    private static int displayColumn(String text, int charIndex) {
        int column = 0;
        for (int i = 0; i < Math.min(charIndex, text.length()); i++) {
            column += text.charAt(i) == '\t' ? TAB_WIDTH : 1;
        }
        return column + Math.max(0, charIndex - text.length());
    }

    private static List<String> splitLines(String source) {
        List<String> result = new ArrayList<>();
        int start = 0;
        int length = source.length();
        for (int i = 0; i < length; i++) {
            char c = source.charAt(i);
            if (c == '\n' || c == '\r') {
                result.add(source.substring(start, i));
                if (c == '\r' && i + 1 < length && source.charAt(i + 1) == '\n') {
                    i++;
                }
                start = i + 1;
            }
        }
        result.add(source.substring(start));
        return result;
    }
}
