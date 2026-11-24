package com.github.rnapoles.jgoldie.format;

import com.github.rnapoles.jgoldie.grmc.GrmSyntax;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.CommentMode;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Formats the text of a GOLD grammar ({@code .grm}) file. It only changes white space: the tokens and the comments
 * come out exactly as they went in, and every line break that matters to the meta-language stays where it is.
 * After formatting, the result is checked against the input and a {@link FormatException} is thrown instead of
 * returning text whose tokens differ.
 *
 * <h2>Style</h2>
 * <ul>
 *   <li>A definition is {@code head = body}, {@code Terminal Name = body} or {@code <Head> ::= body}. The
 *       {@code =} / {@code ::=} of consecutive definitions of the same kind line up (rules also across blank lines,
 *       the other kinds only when adjacent), with one space after the operator.</li>
 *   <li>A line that continues a definition starts with {@code |} (or {@code +} / {@code -} in a set), placed under the
 *       operator (under the middle character of {@code ::=}), and its body lines up with the body above; a line
 *       without such a start is indented to the body.</li>
 *   <li>In rules, tokens are separated by one space. In terminal, set and parameter bodies the spacing between
 *       tokens is kept (adjacent stays adjacent, any gap becomes one space), because it shows how a pattern groups.</li>
 *   <li>Comments are kept verbatim. A comment line between definitions goes to column 0, one inside a definition to
 *       the operator column; a trailing comment follows the code after two spaces. Block comments, and any line that
 *       touches one, are not changed at all.</li>
 *   <li>At most one blank line in a row, none at the start or end of the file, one line break at the end, no trailing
 *       white space. The file keeps its own line break style.</li>
 *   <li>A definition that is not in the shape above (its head and operator are not on one line, or it has a lexical
 *       error) is left as it is, with only trailing white space removed, so a half-written file is safe to format.</li>
 * </ul>
 */
public final class GrammarFormatter {

    private enum Kind { NEWLINE, NONTERMINAL, SETNAME, TERMINAL, PARAMETER, EQUALS, RULE_OP, PIPE, PLUS, MINUS, OTHER }

    private record Tok(Kind kind, String text, int start, int end) {}

    private enum LineKind { BLANK, COMMENT, CODE, VERBATIM }

    private static final class Line {
        final String text;
        final List<Tok> toks = new ArrayList<>();
        boolean verbatim;
        boolean error;
        int commentAt = -1; // offset within the line of a line comment's '!'

        Line(String text) {
            this.text = text;
        }

        LineKind kind() {
            if (verbatim) {
                return LineKind.VERBATIM;
            }
            if (!toks.isEmpty()) {
                return LineKind.CODE;
            }
            return commentAt >= 0 ? LineKind.COMMENT : LineKind.BLANK;
        }

        String trailingComment() {
            return commentAt >= 0 ? text.substring(commentAt).stripTrailing() : "";
        }
    }

    private enum Shape { RULE, SET, TERMINAL, PARAMETER }

    /** A definition and the lines (code, comment, blank) that belong to it. */
    private static final class Statement {
        final List<Line> lines = new ArrayList<>();
        Shape shape; // null: not recognised, to be left as it is
        String head;
        String operator;
        int opColumn;
        Tok last;

        boolean isSet() {
            return lines.get(0).toks.get(0).kind() == Kind.SETNAME;
        }
    }

    /** Text that is passed through: a blank or comment line, or a line that must not change. */
    private record Plain(Line line) {}

    public String format(String text) {
        return format(text, null);
    }

    /** @param eol {@code "\n"}, {@code "\r\n"}, or null to keep the file's own style */
    public String format(String text, String eol) {
        String lineEnd = eol != null ? eol : detectEol(text);
        List<Line> lines = readLines(text);
        List<Object> blocks = group(lines);
        classify(blocks);
        align(blocks);
        String result = write(blocks, lineEnd);
        verify(text, result);
        return result;
    }

    /** True if formatting changes the text. */
    public boolean needsFormatting(String text) {
        return !format(text).equals(text);
    }

    // ---- reading -------------------------------------------------------------------------------

    private static String detectEol(String text) {
        int crlf = 0;
        int lf = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                crlf++;
                i++;
            } else if (c == '\n') {
                lf++;
            }
        }
        return crlf > lf ? "\r\n" : "\n";
    }

    private static List<Line> readLines(String text) {
        List<Line> lines = new ArrayList<>();
        List<Integer> starts = new ArrayList<>();
        int start = 0;
        for (int i = 0; i <= text.length(); i++) {
            boolean end = i == text.length();
            if (!end) {
                char c = text.charAt(i);
                if (c != '\n' && c != '\r') {
                    continue;
                }
            }
            lines.add(new Line(text.substring(start, i)));
            starts.add(start);
            if (end) {
                break;
            }
            if (text.charAt(i) == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                i++;
            }
            start = i + 1;
        }
        for (Token t : GrmSyntax.engine().lex(text, "").tokens()) {
            attach(t, text, lines, starts);
        }
        return lines;
    }

    private static int lineOf(List<Integer> starts, int offset) {
        int lo = 0;
        int hi = starts.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (starts.get(mid) <= offset) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    private static void attach(Token t, String text, List<Line> lines, List<Integer> starts) {
        SymbolType type = t.type();
        if (type == SymbolType.EOF || t.endOffset() <= t.offset()) {
            return;
        }
        int first = lineOf(starts, t.offset());
        if (t.commentMode() == CommentMode.BLOCK || type == SymbolType.COMMENT_START || type == SymbolType.COMMENT_END) {
            int last = lineOf(starts, t.endOffset() - 1);
            for (int i = first; i <= last; i++) {
                lines.get(i).verbatim = true;
            }
            return;
        }
        Line line = lines.get(first);
        if (type == SymbolType.COMMENT_LINE) {
            if (line.commentAt < 0) {
                line.commentAt = t.offset() - starts.get(first);
            }
            return;
        }
        boolean newline = type == SymbolType.TERMINAL && t.name().equalsIgnoreCase("NewLine");
        if (t.commentMode() == CommentMode.LINE || type == SymbolType.WHITESPACE || newline) {
            return;
        }
        Kind kind = switch (t.name().toLowerCase(Locale.ROOT)) {
            case "nonterminal" -> Kind.NONTERMINAL;
            case "setname" -> Kind.SETNAME;
            case "terminal" -> Kind.TERMINAL;
            case "parametername" -> Kind.PARAMETER;
            case "=" -> Kind.EQUALS;
            case "::=" -> Kind.RULE_OP;
            case "|" -> Kind.PIPE;
            case "+" -> Kind.PLUS;
            case "-" -> Kind.MINUS;
            default -> Kind.OTHER;
        };
        if (type == SymbolType.ERROR) {
            line.error = true;
        }
        int base = starts.get(first);
        line.toks.add(new Tok(kind, text.substring(t.offset(), t.endOffset()), t.offset() - base, t.endOffset() - base));
    }

    // ---- grouping lines into definitions -------------------------------------------------------

    /** Splits the lines into {@link Statement}s and {@link Plain} lines, in order. */
    private static List<Object> group(List<Line> lines) {
        List<Object> blocks = new ArrayList<>();
        Statement current = null;
        List<Line> pending = new ArrayList<>(); // blank and comment lines after the current definition
        for (Line line : lines) {
            switch (line.kind()) {
                case CODE -> {
                    Tok first = line.toks.get(0);
                    if (current != null && continues(current, first)) {
                        current.lines.addAll(pending);
                        pending.clear();
                    } else {
                        finish(blocks, current, pending);
                        current = new Statement();
                    }
                    current.lines.add(line);
                    current.last = line.toks.get(line.toks.size() - 1);
                }
                case BLANK, COMMENT -> pending.add(line);
                case VERBATIM -> {
                    finish(blocks, current, pending);
                    current = null;
                    blocks.add(new Plain(line));
                }
            }
        }
        finish(blocks, current, pending);
        return blocks;
    }

    private static void finish(List<Object> blocks, Statement current, List<Line> pending) {
        if (current != null) {
            blocks.add(current);
        }
        for (Line line : pending) {
            blocks.add(new Plain(line));
        }
        pending.clear();
    }

    /** Whether a line starting with {@code next} goes on with the definition (see the meta-language's newline rules). */
    private static boolean continues(Statement current, Tok next) {
        boolean set = current.isSet();
        Kind after = current.last.kind();
        if (after == Kind.EQUALS || after == Kind.RULE_OP || after == Kind.PIPE
                || set && (after == Kind.PLUS || after == Kind.MINUS)) {
            return true;
        }
        Kind k = next.kind();
        return k == Kind.EQUALS || k == Kind.RULE_OP || k == Kind.PIPE || set && (k == Kind.PLUS || k == Kind.MINUS);
    }

    // ---- recognising the shape of each definition ----------------------------------------------

    private static void classify(List<Object> blocks) {
        for (Object block : blocks) {
            if (block instanceof Statement s) {
                classify(s);
            }
        }
    }

    private static void classify(Statement s) {
        if (s.lines.stream().anyMatch(l -> l.error)) {
            return;
        }
        List<Tok> toks = s.lines.get(0).toks;
        Kind first = toks.get(0).kind();
        int head = 1;
        if (first == Kind.TERMINAL) {
            while (head < toks.size() && toks.get(head).kind() == Kind.TERMINAL) {
                head++;
            }
        }
        if (head >= toks.size()) {
            return;
        }
        Kind op = toks.get(head).kind();
        switch (first) {
            case NONTERMINAL -> {
                if (op == Kind.RULE_OP) {
                    s.shape = Shape.RULE;
                }
            }
            case SETNAME -> {
                if (op == Kind.EQUALS) {
                    s.shape = Shape.SET;
                }
            }
            case PARAMETER -> {
                if (op == Kind.EQUALS) {
                    s.shape = Shape.PARAMETER;
                }
            }
            case TERMINAL -> {
                if (op == Kind.EQUALS) {
                    s.shape = Shape.TERMINAL;
                }
            }
            default -> { }
        }
        if (s.shape != null) {
            StringBuilder name = new StringBuilder();
            for (int i = 0; i < head; i++) {
                name.append(i > 0 ? " " : "").append(toks.get(i).text());
            }
            s.head = name.toString();
            s.operator = toks.get(head).text();
        }
    }

    // ---- alignment -----------------------------------------------------------------------------

    /** Gives every definition the column of its operator: the longest head of its group plus one space. */
    private static void align(List<Object> blocks) {
        List<Statement> group = new ArrayList<>();
        Shape shape = null;
        boolean sawBlank = false;
        for (Object block : blocks) {
            if (block instanceof Statement s && s.shape != null) {
                boolean joins = !group.isEmpty() && s.shape == shape && (!sawBlank || shape == Shape.RULE);
                if (!joins) {
                    setColumns(group);
                    group.clear();
                }
                group.add(s);
                shape = s.shape;
                sawBlank = false;
            } else if (block instanceof Plain p && p.line().kind() == LineKind.BLANK) {
                sawBlank = true;
            } else {
                setColumns(group);
                group.clear();
                shape = null;
                sawBlank = false;
            }
        }
        setColumns(group);
    }

    private static void setColumns(List<Statement> group) {
        int column = group.stream().mapToInt(s -> s.head.length()).max().orElse(0) + 1;
        group.forEach(s -> s.opColumn = column);
    }

    // ---- writing -------------------------------------------------------------------------------

    private static String write(List<Object> blocks, String eol) {
        List<String> out = new ArrayList<>();
        for (Object block : blocks) {
            if (block instanceof Plain p) {
                writePlain(p.line(), out, 0);
            } else {
                writeStatement((Statement) block, out);
            }
        }
        while (!out.isEmpty() && out.get(out.size() - 1).isEmpty()) {
            out.remove(out.size() - 1);
        }
        return out.isEmpty() ? "" : String.join(eol, out) + eol;
    }

    private static void writePlain(Line line, List<String> out, int indent) {
        switch (line.kind()) {
            case BLANK -> addBlank(out);
            case COMMENT -> out.add(" ".repeat(indent) + line.text.strip());
            default -> out.add(line.text.stripTrailing());
        }
    }

    private static void addBlank(List<String> out) {
        if (!out.isEmpty() && !out.get(out.size() - 1).isEmpty()) {
            out.add("");
        }
    }

    private static void writeStatement(Statement s, List<String> out) {
        if (s.shape == null) {
            for (Line line : s.lines) {
                if (line.kind() == LineKind.BLANK) {
                    addBlank(out);
                } else {
                    out.add(line.text.stripTrailing());
                }
            }
            return;
        }
        int bodyColumn = s.opColumn + s.operator.length() + 1;
        boolean first = true;
        for (Line line : s.lines) {
            switch (line.kind()) {
                case BLANK -> addBlank(out);
                case COMMENT -> out.add(" ".repeat(s.opColumn) + line.text.strip());
                default -> {
                    out.add(first ? firstLine(s, line, bodyColumn) : continuation(s, line, bodyColumn));
                    first = false;
                }
            }
        }
    }

    private static String firstLine(Statement s, Line line, int bodyColumn) {
        int headTokens = headTokenCount(line);
        String body = join(line.toks, headTokens + 1, s.shape == Shape.RULE);
        StringBuilder sb = new StringBuilder(s.head);
        sb.append(" ".repeat(s.opColumn - s.head.length())).append(s.operator);
        if (!body.isEmpty()) {
            sb.append(' ').append(body);
        }
        return withComment(sb, line);
    }

    private static int headTokenCount(Line line) {
        int n = 1;
        if (line.toks.get(0).kind() == Kind.TERMINAL) {
            while (n < line.toks.size() && line.toks.get(n).kind() == Kind.TERMINAL) {
                n++;
            }
        }
        return n;
    }

    private static String continuation(Statement s, Line line, int bodyColumn) {
        Tok first = line.toks.get(0);
        boolean leadingOperator = first.kind() == Kind.PIPE || first.kind() == Kind.PLUS || first.kind() == Kind.MINUS;
        StringBuilder sb = new StringBuilder();
        if (leadingOperator) {
            String rest = join(line.toks, 1, s.shape == Shape.RULE);
            // under the operator; for the three characters of ::= under the middle one, as in the sample grammars
            int barColumn = s.opColumn + (s.operator.length() > 1 ? 1 : 0);
            sb.append(" ".repeat(barColumn)).append(first.text());
            if (!rest.isEmpty()) {
                sb.append(" ".repeat(Math.max(1, bodyColumn - barColumn - first.text().length()))).append(rest);
            }
        } else {
            sb.append(" ".repeat(bodyColumn)).append(join(line.toks, 0, s.shape == Shape.RULE));
        }
        return withComment(sb, line);
    }

    private static String withComment(StringBuilder code, Line line) {
        String comment = line.trailingComment();
        return comment.isEmpty() ? code.toString() : code + "  " + comment;
    }

    /** The tokens from {@code from} on: one space between them (rules), or as in the source: none or one. */
    private static String join(List<Tok> toks, int from, boolean spaced) {
        StringBuilder sb = new StringBuilder();
        for (int i = from; i < toks.size(); i++) {
            if (i > from && (spaced || toks.get(i).start() > toks.get(i - 1).end())) {
                sb.append(' ');
            }
            sb.append(toks.get(i).text());
        }
        return sb.toString();
    }

    // ---- safety net ----------------------------------------------------------------------------

    private static void verify(String before, String after) {
        if (!significant(before).equals(significant(after))) {
            throw new FormatException("Formatting would change more than white space; the file was left alone. "
                    + "This is a bug in the formatter.");
        }
        List<String> a = tokenTexts(before);
        List<String> b = tokenTexts(after);
        if (!a.equals(b)) {
            throw new FormatException("Formatting would change the tokens of the grammar; the file was left alone. "
                    + "This is a bug in the formatter.");
        }
    }

    private static String significant(String text) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isWhitespace(text.charAt(i))) {
                sb.append(text.charAt(i));
            }
        }
        return sb.toString();
    }

    private static List<String> tokenTexts(String text) {
        List<String> result = new ArrayList<>();
        for (Token t : GrmSyntax.engine().lex(text, "").tokens()) {
            if (t.type() != SymbolType.WHITESPACE && t.type() != SymbolType.EOF
                    && !(t.type() == SymbolType.TERMINAL && t.name().equalsIgnoreCase("NewLine"))
                    && t.commentMode() == CommentMode.NONE) {
                result.add(text.substring(t.offset(), t.endOffset()));
            }
        }
        return result;
    }
}
