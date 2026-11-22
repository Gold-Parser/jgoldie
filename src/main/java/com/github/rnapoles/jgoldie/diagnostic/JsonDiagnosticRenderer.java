package com.github.rnapoles.jgoldie.diagnostic;

import com.github.rnapoles.jgoldie.token.SourceSpan;
import java.util.List;

/**
 * Diagnostics as JSON, for editors and language servers. A report is one document:
 *
 * <pre>{@code
 * {"diagnostics":[{"severity":"error","code":"unexpected-token","message":"...","file":"f.calc",
 *   "line":1,"column":6,"endLine":1,"endColumn":7,"offset":5,"endOffset":6,
 *   "range":{"start":{"line":0,"character":5},"end":{"line":0,"character":6}},
 *   "found":"/","expected":["'('","'-'","Number"],
 *   "suggestion":{"action":"delete","text":"/","line":1,"column":6,...}}],
 *  "errorCount":1,"warningCount":0}
 * }</pre>
 *
 * <p>{@code line}, {@code column} and {@code endLine}/{@code endColumn} are 1-based like everywhere in Goldie,
 * and the end is exclusive. {@code offset}s are 0-based UTF-16 offsets. {@code range} follows the Language Server
 * Protocol (0-based line and UTF-16 character), so it can be passed on unchanged. The full list of expected
 * tokens is always given.
 */
public final class JsonDiagnosticRenderer implements DiagnosticRenderer {
    private final boolean pretty;

    public JsonDiagnosticRenderer() {
        this(false);
    }

    public JsonDiagnosticRenderer(boolean pretty) {
        this.pretty = pretty;
    }

    @Override
    public String render(Diagnostic diagnostic) {
        StringBuilder sb = new StringBuilder();
        appendDiagnostic(sb, diagnostic, 0);
        return sb.toString();
    }

    @Override
    public String render(List<Diagnostic> diagnostics) {
        long errors = diagnostics.stream().filter(Diagnostic::isError).count();
        StringBuilder sb = new StringBuilder("{");
        newline(sb, 1);
        sb.append("\"diagnostics\":").append(pretty ? " [" : "[");
        for (int i = 0; i < diagnostics.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            newline(sb, 2);
            appendDiagnostic(sb, diagnostics.get(i), 2);
        }
        if (!diagnostics.isEmpty()) {
            newline(sb, 1);
        }
        sb.append("],");
        newline(sb, 1);
        sb.append("\"errorCount\":").append(pretty ? " " : "").append(errors).append(',');
        newline(sb, 1);
        sb.append("\"warningCount\":").append(pretty ? " " : "").append(diagnostics.size() - errors);
        newline(sb, 0);
        return sb.append("}\n").toString();
    }

    private void appendDiagnostic(StringBuilder sb, Diagnostic d, int depth) {
        Fields f = new Fields(sb, depth + 1);
        sb.append('{');
        f.string("severity", d.severity().label());
        f.string("code", d.kind().code());
        f.string("message", d.message());
        f.string("file", d.file());
        position(f, d.span());
        f.raw("range", range(d.span()));
        f.string("found", d.found());
        f.raw("expected", array(d.expected()));
        if (d.suggestion() != null) {
            StringBuilder s = new StringBuilder("{\"action\":").append(pretty ? " " : "")
                    .append(quote(d.suggestion().action().name().toLowerCase(java.util.Locale.ROOT)))
                    .append(",\"text\":").append(pretty ? " " : "").append(quote(d.suggestion().text()))
                    .append(",\"line\":").append(d.suggestion().at().line())
                    .append(",\"column\":").append(d.suggestion().at().column())
                    .append(",\"endLine\":").append(d.suggestion().at().endLine())
                    .append(",\"endColumn\":").append(d.suggestion().at().endColumn())
                    .append(",\"offset\":").append(d.suggestion().at().offset())
                    .append(",\"endOffset\":").append(d.suggestion().at().endOffset())
                    .append(",\"description\":").append(pretty ? " " : "").append(quote(d.suggestion().describe()))
                    .append('}');
            f.raw("suggestion", s.toString());
        }
        newline(sb, depth);
        sb.append('}');
    }

    private void position(Fields f, SourceSpan s) {
        f.number("line", s.line());
        f.number("column", s.column());
        f.number("endLine", s.endLine());
        f.number("endColumn", s.endColumn());
        f.number("offset", s.offset());
        f.number("endOffset", s.endOffset());
    }

    private String range(SourceSpan s) {
        String colon = pretty ? ": " : ":";
        return "{\"start\"" + colon + "{\"line\"" + colon + Math.max(s.line() - 1, 0) + ",\"character\"" + colon
                + Math.max(s.column() - 1, 0) + "},\"end\"" + colon + "{\"line\"" + colon + Math.max(s.endLine() - 1, 0)
                + ",\"character\"" + colon + Math.max(s.endColumn() - 1, 0) + "}}";
    }

    private String array(List<String> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            sb.append(i > 0 ? (pretty ? ", " : ",") : "").append(quote(items.get(i)));
        }
        return sb.append(']').toString();
    }

    private void newline(StringBuilder sb, int depth) {
        if (pretty) {
            sb.append('\n').append("  ".repeat(depth));
        }
    }

    /** Writes the members of one JSON object. */
    private final class Fields {
        private final StringBuilder sb;
        private final int depth;
        private boolean first = true;

        Fields(StringBuilder sb, int depth) {
            this.sb = sb;
            this.depth = depth;
        }

        void string(String name, String value) {
            raw(name, quote(value));
        }

        void number(String name, int value) {
            raw(name, Integer.toString(value));
        }

        void raw(String name, String json) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            newline(sb, depth);
            sb.append(quote(name)).append(pretty ? ": " : ":").append(json);
        }
    }

    static String quote(String text) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
