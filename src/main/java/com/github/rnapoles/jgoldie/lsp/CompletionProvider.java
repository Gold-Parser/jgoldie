package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.grmc.ast.BuiltinCharSets;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Kind;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Statement;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.TokKind;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Tok;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Completion for grammar files, chosen by what the text around the cursor can be:
 *
 * <ul>
 *   <li>after {@code <}: the nonterminals; after <code>{</code>: the sets (built-in ones too); after {@code "} at
 *       the start of a line: the parameter names. The closing delimiter is added if it is not there yet.</li>
 *   <li>in the body of a rule: nonterminals and terminals; in a terminal or set definition: sets;
 *       in a parameter: its values ({@code Start Symbol}, {@code Case Sensitive}, {@code Character Mapping}).</li>
 *   <li>after a name: the {@code =} or {@code ::=} that must follow.</li>
 *   <li>at the start of a definition: snippets for a parameter, set, terminal and rule.</li>
 *   <li>nothing inside comments, quoted literals and {@code [set literals]}.</li>
 * </ul>
 */
public final class CompletionProvider {
    private static final List<String> PARAMETERS = List.of("Name", "Version", "Author", "About", "Start Symbol",
            "Case Sensitive", "Character Mapping", "Auto Whitespace", "Virtual Terminals");
    private static final int CLASS = 7;
    private static final int ENUM = 13;
    private static final int KEYWORD = 14;
    private static final int SNIPPET = 15;
    private static final int PROPERTY = 10;
    private static final int ENUM_MEMBER = 20;
    private static final int CONSTANT = 21;
    private static final int OPERATOR = 24;

    private enum Open { NONE, NONTERMINAL, SET, PARAMETER, LITERAL, SET_LITERAL, COMMENT }

    private record Context(Open open, int openAt) {}

    public Map<String, Object> complete(GrammarDocument doc, int offset) {
        List<Object> items = new ArrayList<>();
        String text = doc.text();
        int cursor = Math.max(0, Math.min(offset, text.length()));
        int lineStart = doc.positions().lineStart(doc.positions().lineOf(cursor));
        Context context = scanLine(text, lineStart, cursor);
        switch (context.open()) {
            case NONTERMINAL -> delimited(doc, items, text, cursor, context.openAt(), '>', Kind.NONTERMINAL);
            case SET -> delimited(doc, items, text, cursor, context.openAt(), '}', Kind.SET);
            case PARAMETER -> {
                if (text.substring(lineStart, context.openAt()).isBlank()) {
                    parameterNames(doc, items, text, cursor, context.openAt());
                }
            }
            case NONE -> bare(doc, items, text, cursor, lineStart);
            default -> { }
        }
        return Json.obj("isIncomplete", false, "items", items);
    }

    /** Finds which construct is still open at the cursor by reading the line up to it. */
    private static Context scanLine(String text, int lineStart, int cursor) {
        Open open = Open.NONE;
        int openAt = -1;
        boolean quoted = false; // inside '...' within a set literal
        for (int i = lineStart; i < cursor; i++) {
            char c = text.charAt(i);
            switch (open) {
                case NONE -> {
                    switch (c) {
                        case '!' -> {
                            return new Context(Open.COMMENT, i);
                        }
                        case '<' -> { open = Open.NONTERMINAL; openAt = i; }
                        case '{' -> { open = Open.SET; openAt = i; }
                        case '"' -> { open = Open.PARAMETER; openAt = i; }
                        case '\'' -> { open = Open.LITERAL; openAt = i; }
                        case '[' -> { open = Open.SET_LITERAL; openAt = i; quoted = false; }
                        default -> { }
                    }
                }
                case NONTERMINAL -> { if (c == '>') { open = Open.NONE; } }
                case SET -> { if (c == '}') { open = Open.NONE; } }
                case PARAMETER -> { if (c == '"') { open = Open.NONE; } }
                case LITERAL -> { if (c == '\'') { open = Open.NONE; } }
                case SET_LITERAL -> {
                    if (c == '\'') {
                        quoted = !quoted;
                    } else if (c == ']' && !quoted) {
                        open = Open.NONE;
                    }
                }
                default -> { }
            }
        }
        return new Context(open, openAt);
    }

    // ---- after an opening delimiter ------------------------------------------------------------

    private void delimited(GrammarDocument doc, List<Object> items, String text, int cursor, int openAt,
                           char close, Kind kind) {
        int from = openAt + 1;
        boolean closed = cursor < text.length() && text.charAt(cursor) == close;
        for (String name : doc.namesOf(kind)) {
            String detail = kind == Kind.SET ? "set" : "nonterminal";
            items.add(item(doc, name, kind == Kind.SET ? ENUM : CLASS, detail, from, cursor,
                    closed ? name : name + close, "0_" + name));
        }
        if (kind == Kind.SET) {
            for (String name : builtinSets(doc)) {
                items.add(item(doc, name, ENUM_MEMBER, "built-in set", from, cursor, closed ? name : name + close,
                        "1_" + name));
            }
        }
    }

    private void parameterNames(GrammarDocument doc, List<Object> items, String text, int cursor, int openAt) {
        boolean closed = cursor < text.length() && text.charAt(cursor) == '"';
        for (String name : PARAMETERS) {
            items.add(item(doc, name, PROPERTY, "grammar parameter", openAt + 1, cursor,
                    closed ? name : name + '"', "0_" + name));
        }
    }

    // ---- outside any delimiter -----------------------------------------------------------------

    private void bare(GrammarDocument doc, List<Object> items, String text, int cursor, int lineStart) {
        int wordStart = cursor;
        while (wordStart > lineStart && isWordChar(text.charAt(wordStart - 1))) {
            wordStart--;
        }
        Tok before = doc.tokenBefore(wordStart);
        boolean startOfLine = text.substring(lineStart, wordStart).isBlank();
        if (before == null || startOfLine && !continuesBefore(before)) {
            if (startOfLine) {
                snippets(doc, items, wordStart, cursor);
            }
            return;
        }
        Statement s = before.statement;
        if (s == null) {
            return;
        }
        if (!s.operatorBefore(wordStart)) {
            if (s.headKind() == TokKind.NONTERMINAL) {
                items.add(keyword(doc, "::=", wordStart, cursor));
            } else if (s.headKind() == TokKind.SETNAME || s.headKind() == TokKind.TERMINAL
                    || s.headKind() == TokKind.PARAMETER) {
                items.add(keyword(doc, "=", wordStart, cursor));
            }
            return;
        }
        switch (s.headKind()) {
            case NONTERMINAL -> ruleBody(doc, items, wordStart, cursor);
            case SETNAME -> setNames(doc, items, wordStart, cursor, false);
            case TERMINAL -> setNames(doc, items, wordStart, cursor, true);
            case PARAMETER -> parameterValues(doc, items, GrammarDocument.parameterName(s), wordStart, cursor);
            default -> { }
        }
    }

    private static boolean continuesBefore(Tok before) {
        return switch (before.kind) {
            case EQUALS, RULE_OP, PIPE, PLUS, MINUS -> true;
            default -> false;
        };
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.';
    }

    private void ruleBody(GrammarDocument doc, List<Object> items, int from, int to) {
        for (String name : doc.namesOf(Kind.NONTERMINAL)) {
            items.add(item(doc, "<" + name + ">", CLASS, "nonterminal", from, to, "<" + name + ">", "0_" + name));
        }
        for (String name : doc.namesOf(Kind.TERMINAL)) {
            if (name.indexOf(' ') < 0 && !reserved(name)) {
                items.add(item(doc, name, CONSTANT, "terminal", from, to, name, "1_" + name));
            }
        }
        items.add(keyword(doc, "|", from, to));
    }

    private static boolean reserved(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.equals("whitespace") || n.equals("comment line") || n.equals("comment start") || n.equals("comment end");
    }

    private void setNames(GrammarDocument doc, List<Object> items, int from, int to, boolean terminal) {
        for (String name : doc.namesOf(Kind.SET)) {
            items.add(item(doc, "{" + name + "}", ENUM, "set", from, to, "{" + name + "}", "0_" + name));
        }
        for (String name : builtinSets(doc)) {
            items.add(item(doc, "{" + name + "}", ENUM_MEMBER, "built-in set", from, to, "{" + name + "}", "1_" + name));
        }
        items.add(keyword(doc, "|", from, to));
        if (!terminal) {
            items.add(keyword(doc, "+", from, to));
            items.add(keyword(doc, "-", from, to));
        }
    }

    private void parameterValues(GrammarDocument doc, List<Object> items, String parameter, int from, int to) {
        if (parameter == null) {
            return;
        }
        switch (parameter.toLowerCase(Locale.ROOT)) {
            case "start symbol" -> {
                for (String name : doc.namesOf(Kind.NONTERMINAL)) {
                    items.add(item(doc, "<" + name + ">", CLASS, "nonterminal", from, to, "<" + name + ">", "0_" + name));
                }
            }
            case "case sensitive", "auto whitespace" -> {
                items.add(item(doc, "True", ENUM_MEMBER, "true", from, to, "True", "0_a"));
                items.add(item(doc, "False", ENUM_MEMBER, "false", from, to, "False", "0_b"));
            }
            case "character mapping" -> {
                items.add(item(doc, "Unicode", ENUM_MEMBER, "character mapping", from, to, "Unicode", "0_a"));
                items.add(item(doc, "Windows-1252", ENUM_MEMBER, "character mapping (default)", from, to,
                        "Windows-1252", "0_b"));
                items.add(item(doc, "ANSI", ENUM_MEMBER, "same as Windows-1252", from, to, "ANSI", "0_c"));
            }
            default -> { }
        }
    }

    private void snippets(GrammarDocument doc, List<Object> items, int from, int to) {
        items.add(snippet(doc, "\"Start Symbol\"", "start symbol parameter", from, to, "\"Start Symbol\" = <${1:Name}>"));
        items.add(snippet(doc, "\"Name\"", "name parameter", from, to, "\"Name\" = '${1:My Language}'"));
        items.add(snippet(doc, "rule", "nonterminal rule", from, to, "<${1:Name}> ::= ${2}"));
        items.add(snippet(doc, "set", "character set", from, to, "{${1:Name}} = ${2:{Letter\\}}"));
        items.add(snippet(doc, "terminal", "terminal definition", from, to, "${1:Name} = ${2:{Letter\\}+}"));
        for (String p : PARAMETERS) {
            if (!p.equals("Start Symbol") && !p.equals("Name")) {
                items.add(snippet(doc, "\"" + p + "\"", "grammar parameter", from, to, "\"" + p + "\" = ${1}"));
            }
        }
    }

    private static List<String> builtinSets(GrammarDocument doc) {
        List<String> names = new ArrayList<>();
        List<String> defined = doc.namesOf(Kind.SET).stream().map(n -> n.toLowerCase(Locale.ROOT)).toList();
        for (var entry : BuiltinCharSets.createTable().entries()) {
            if (!defined.contains(entry.name().toLowerCase(Locale.ROOT))) {
                names.add(entry.name());
            }
        }
        return names;
    }

    // ---- items ---------------------------------------------------------------------------------

    private static Map<String, Object> item(GrammarDocument doc, String label, int kind, String detail, int from,
                                            int to, String newText, String sortText) {
        return Json.obj("label", label, "kind", kind, "detail", detail, "sortText", sortText,
                "textEdit", Json.obj("range", doc.positions().range(from, to), "newText", newText));
    }

    private static Map<String, Object> keyword(GrammarDocument doc, String text, int from, int to) {
        return Json.obj("label", text, "kind", text.length() > 1 && !text.equals("::=") ? KEYWORD : OPERATOR,
                "sortText", "9_" + text, "textEdit", Json.obj("range", doc.positions().range(from, to), "newText", text));
    }

    private static Map<String, Object> snippet(GrammarDocument doc, String label, String detail, int from, int to,
                                               String body) {
        return Json.obj("label", label, "kind", SNIPPET, "detail", detail, "insertTextFormat", 2,
                "sortText", "5_" + label, "textEdit", Json.obj("range", doc.positions().range(from, to), "newText", body));
    }
}
