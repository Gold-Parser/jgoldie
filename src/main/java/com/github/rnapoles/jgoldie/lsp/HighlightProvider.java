package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.grmc.ast.BuiltinCharSets;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Kind;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Statement;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Symbol;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Tok;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.TokKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Syntax highlighting as LSP semantic tokens ({@code textDocument/semanticTokens}). Every piece of a grammar is put in a
 * {@link HighlightCategory}; the category decides the token type and modifiers the editor colours it by.
 *
 * <p><b>Decisions:</b> the classification uses the same index as navigation ({@link GrammarDocument}), so it works
 * while the file has errors. A name keeps its brackets in its token ({@code <Expr>}, {@code {Digit}}). A set that
 * is not defined in the file but is a built-in one ({@code {Letter}}) is {@code builtinSet}, others {@code set}.
 * An unquoted terminal is a {@code terminal} where it is defined or used in a rule, anywhere else (the characters of a
 * terminal's pattern, parameter values) it is a {@code literal}. Comments over several lines are split per line,
 * because clients need not support tokens that span lines.
 */
public final class HighlightProvider {
    /** The token types of the legend, in index order. */
    public static final List<String> TOKEN_TYPES = tokenTypes();
    /** The token modifiers of the legend, in bit order: bit 0 is {@code declaration}, bit 1 {@code defaultLibrary}. */
    public static final List<String> TOKEN_MODIFIERS = List.of("declaration", "defaultLibrary");

    private record Span(int start, int end, HighlightCategory category, boolean declaration) {}

    private static List<String> tokenTypes() {
        List<String> types = new ArrayList<>();
        for (HighlightCategory c : HighlightCategory.values()) {
            if (!types.contains(c.tokenType())) {
                types.add(c.tokenType());
            }
        }
        return List.copyOf(types);
    }

    public static Map<String, Object> legend() {
        return Json.obj("tokenTypes", TOKEN_TYPES, "tokenModifiers", TOKEN_MODIFIERS);
    }

    /** The encoded tokens of the whole document: five integers per token, positions relative to the previous token. */
    public List<Integer> tokens(GrammarDocument doc) {
        return tokens(doc, 0, doc.text().length());
    }

    /** The encoded tokens that overlap {@code [from, to)}. */
    public List<Integer> tokens(GrammarDocument doc, int from, int to) {
        List<Span> spans = new ArrayList<>(classify(doc));
        spans.sort(Comparator.comparingInt(Span::start));
        Positions positions = doc.positions();
        List<Integer> data = new ArrayList<>();
        int previousLine = 0;
        int previousChar = 0;
        for (Span span : spans) {
            if (span.end() <= from || span.start() >= to) {
                continue;
            }
            int line = positions.lineOf(span.start());
            int character = span.start() - positions.lineStart(line);
            data.add(line - previousLine);
            data.add(line == previousLine ? character - previousChar : character);
            data.add(span.end() - span.start());
            data.add(TOKEN_TYPES.indexOf(span.category().tokenType()));
            data.add((span.declaration() ? 1 : 0) | (span.category().modifier() != null
                    ? 1 << TOKEN_MODIFIERS.indexOf(span.category().modifier()) : 0));
            previousLine = line;
            previousChar = character;
        }
        return data;
    }

    private List<Span> classify(GrammarDocument doc) {
        List<Span> spans = new ArrayList<>();
        Map<Integer, Symbol> byStart = new HashMap<>();
        for (Symbol s : doc.symbols()) {
            byStart.put(s.tokenStart(), s);
        }
        for (Tok tok : doc.tokens()) {
            Symbol symbol = byStart.get(tok.start);
            HighlightCategory category = categoryOf(doc, tok, symbol);
            if (category != null) {
                spans.add(new Span(tok.start, tok.end, category, symbol != null && symbol.definition()));
            }
        }
        for (int[] range : doc.commentRanges()) {
            addPerLine(doc.text(), range[0], range[1], spans);
        }
        return spans;
    }

    private static HighlightCategory categoryOf(GrammarDocument doc, Tok tok, Symbol symbol) {
        if (symbol != null) {
            return switch (symbol.kind()) {
                case NONTERMINAL -> HighlightCategory.NONTERMINAL;
                case TERMINAL -> HighlightCategory.TERMINAL;
                case SET -> isBuiltin(doc, symbol) ? HighlightCategory.BUILTIN_SET : HighlightCategory.SET;
            };
        }
        return switch (tok.kind) {
            case NEWLINE -> null;
            case NONTERMINAL -> HighlightCategory.NONTERMINAL;
            case SETNAME -> HighlightCategory.SET;
            case PARAMETER -> HighlightCategory.PARAMETER;
            case SETLITERAL -> HighlightCategory.SET_LITERAL;
            case TERMINAL -> isTerminalHead(tok) ? HighlightCategory.TERMINAL : HighlightCategory.LITERAL;
            default -> HighlightCategory.OPERATOR;
        };
    }

    private static boolean isBuiltin(GrammarDocument doc, Symbol symbol) {
        return !symbol.definition() && doc.definitionsOf(symbol).isEmpty()
                && BuiltinCharSets.createTable().contains(symbol.name());
    }

    /** The second and later words of a terminal name such as {@code Comment Line}. */
    private static boolean isTerminalHead(Tok tok) {
        Statement s = tok.statement;
        if (s == null || s.headKind() != TokKind.TERMINAL || s.operatorIndex != s.headCount
                || s.tokens.get(0).text.startsWith("'")) {
            return false;
        }
        return s.tokens.indexOf(tok) < s.headCount;
    }

    private static void addPerLine(String text, int start, int end, List<Span> spans) {
        int segment = start;
        for (int i = start; i <= end; i++) {
            boolean lineBreak = i < end && (text.charAt(i) == '\n' || text.charAt(i) == '\r');
            if (lineBreak || i == end) {
                if (i > segment) {
                    spans.add(new Span(segment, i, HighlightCategory.COMMENT, false));
                }
                segment = i + 1;
            }
        }
    }
}
