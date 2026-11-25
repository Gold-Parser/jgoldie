package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.grmc.GrmSyntax;
import com.github.rnapoles.jgoldie.lexer.LexResult;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.CommentMode;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the editor features need to know about the text of a {@code .grm} file: where each {@code <nonterminal>},
 * {@code {set}} and terminal is defined and used, and how the text divides into statements.
 *
 * <p><b>Decision:</b> the index is built from the lexer of the bundled GOLD meta-language ({@code grm.cgt}) and a few
 * line-based rules, not from the full parse. The lexer never fails and the line-based rules mirror how the
 * meta-language works (a definition is {@code head = body} or {@code <head> ::= body}, and only {@code |}, {@code +},
 * {@code -} or a trailing {@code =} continue it on the next line), so definition, rename and completion keep working
 * while the file has syntax errors, which is exactly when an editor is used most.
 */
public final class GrammarDocument {

    /** The kinds of names a grammar defines. Names are case-insensitive, like in the compiler. */
    public enum Kind { NONTERMINAL, SET, TERMINAL }

    /** What a definition in the file declares; {@code PARAMETER} is a {@code "Name" = value} line. */
    public enum DefinitionKind { PARAMETER, NONTERMINAL, SET, TERMINAL }

    /**
     * One definition as a whole: a parameter line, a rule ({@code <A> ::= ...} with all its {@code |} lines), a set or a
     * terminal. A nonterminal with several rule statements has several definitions.
     *
     * @param name      the name without delimiters ({@code Expr}, {@code Digit Set}, {@code Start Symbol})
     * @param start     where the definition starts (its first token)
     * @param end       where it ends (exclusive, its last token)
     * @param nameStart where the name inside the head starts
     * @param nameEnd   where it ends
     * @param body      the text after the {@code =} or {@code ::=}, as written (may span lines)
     */
    public record Definition(DefinitionKind kind, String name, int start, int end, int nameStart, int nameEnd,
                             String body) {}

    /**
     * A definition or use of a name.
     *
     * @param nameStart where the name starts, without the {@code <} {@code >} or {@code {} {@code }}
     * @param nameEnd   where the name ends (exclusive)
     * @param tokenStart start of the whole token including delimiters
     * @param tokenEnd   end of the whole token (exclusive)
     */
    public record Symbol(Kind kind, String name, int nameStart, int nameEnd, int tokenStart, int tokenEnd,
                         boolean definition) {
        public String key() {
            return GrammarDocument.key(kind, name);
        }

        public boolean containsOffset(int offset) {
            return offset >= tokenStart && offset <= tokenEnd;
        }
    }

    enum TokKind { NEWLINE, NONTERMINAL, SETNAME, TERMINAL, SETLITERAL, PARAMETER, EQUALS, RULE_OP, PIPE, PLUS, MINUS, OTHER }

    /** One significant token of the file. */
    static final class Tok {
        final TokKind kind;
        final String text;
        final int start;
        final int end;
        Statement statement;

        Tok(TokKind kind, String text, int start, int end) {
            this.kind = kind;
            this.text = text;
            this.start = start;
            this.end = end;
        }
    }

    /** One definition: its tokens, its head (the defined name) and where the {@code =} or {@code ::=} is. */
    static final class Statement {
        final List<Tok> tokens = new ArrayList<>();
        int headCount;
        int operatorIndex = -1;

        TokKind headKind() {
            return tokens.get(0).kind;
        }

        /** The index of the first token after the operator that is not before {@code offset}, if the operator is there. */
        boolean operatorBefore(int offset) {
            return operatorIndex >= 0 && tokens.get(operatorIndex).end <= offset;
        }

        boolean isRule() {
            return headKind() == TokKind.NONTERMINAL && operatorIndex >= 0 && operatorIndex == headCount
                    && tokens.get(operatorIndex).kind == TokKind.RULE_OP;
        }
    }

    private final String text;
    private final Positions positions;
    private final List<Tok> toks = new ArrayList<>();
    private final List<Statement> statements = new ArrayList<>();
    private final List<Symbol> symbols = new ArrayList<>();
    private final List<Definition> definitions = new ArrayList<>();
    private final List<int[]> commentRanges = new ArrayList<>();

    private GrammarDocument(String text) {
        this.text = text;
        this.positions = new Positions(text);
    }

    public static GrammarDocument of(String text) {
        GrammarDocument doc = new GrammarDocument(text);
        doc.readTokens();
        doc.splitStatements();
        doc.collectSymbols();
        doc.collectDefinitions();
        return doc;
    }

    public String text() {
        return text;
    }

    public Positions positions() {
        return positions;
    }

    public List<Symbol> symbols() {
        return symbols;
    }

    /** The definitions in file order. */
    public List<Definition> definitions() {
        return definitions;
    }

    /** The definition whose head names {@code symbol} at that place, or null if {@code symbol} is a use. */
    public Definition definitionOf(Symbol symbol) {
        for (Definition d : definitions) {
            if (d.nameStart() == symbol.nameStart() && d.kind().name().equals(symbol.kind().name())) {
                return d;
            }
        }
        return null;
    }

    /** The text of a definition exactly as written, from its first to its last token. */
    public String sourceOf(Definition d) {
        return text.substring(d.start(), d.end());
    }

    /**
     * The range to delete to remove a definition: its whole lines, when nothing else is on them, else just its text.
     * A trailing blank line is removed with it so removing does not leave gaps.
     */
    public int[] removalRange(Definition d) {
        int firstLine = positions.lineOf(d.start());
        int lastLine = positions.lineOf(d.end());
        int from = positions.lineStart(firstLine);
        int to = lastLine + 1 < positions.lineCount() ? positions.lineStart(lastLine + 1) : text.length();
        if (!text.substring(from, d.start()).isBlank() || !text.substring(d.end(), to).isBlank()) {
            return new int[] {d.start(), d.end()};
        }
        int next = lastLine + 1;
        if (next < positions.lineCount()) {
            int nextEnd = next + 1 < positions.lineCount() ? positions.lineStart(next + 1) : text.length();
            if (nextEnd > to && text.substring(to, nextEnd).isBlank()) {
                to = nextEnd; // the blank line that separated this definition from the next one
            }
        }
        return new int[] {from, to};
    }

    /** The token containing the offset (its end counts), or null. */
    Tok tokenAt(int offset) {
        for (Tok t : toks) {
            if (t.kind != TokKind.NEWLINE && offset >= t.start && offset <= t.end) {
                return t;
            }
        }
        return null;
    }

    /** The significant tokens (no whitespace or comments), including line breaks; for syntax highlighting. */
    List<Tok> tokens() {
        return toks;
    }

    /** Where comments are, as {@code [start, end)} offsets; a block comment over several lines is one range. */
    List<int[]> commentRanges() {
        return commentRanges;
    }

    public static String key(Kind kind, String name) {
        return kind + ":" + name.toLowerCase(Locale.ROOT);
    }

    /** The name under the cursor; where two names touch, the one the cursor is inside of or at the end of. */
    public Symbol symbolAt(int offset) {
        Symbol touching = null;
        for (Symbol s : symbols) {
            if (offset > s.tokenStart() && offset <= s.tokenEnd()) {
                return s;
            }
            if (s.containsOffset(offset) && touching == null) {
                touching = s;
            }
        }
        return touching;
    }

    public List<Symbol> definitionsOf(Symbol symbol) {
        return symbols.stream().filter(s -> s.definition() && s.key().equals(symbol.key())).toList();
    }

    /** Every definition and use of the same name. */
    public List<Symbol> occurrencesOf(Symbol symbol) {
        return symbols.stream().filter(s -> s.key().equals(symbol.key())).toList();
    }

    /** The distinct names of a kind, as first spelled, those with a definition first. */
    public List<String> namesOf(Kind kind) {
        Map<String, String> names = new LinkedHashMap<>();
        for (Symbol s : symbols) {
            if (s.kind() == kind && s.definition()) {
                names.putIfAbsent(s.key(), s.name());
            }
        }
        for (Symbol s : symbols) {
            if (s.kind() == kind) {
                names.putIfAbsent(s.key(), s.name());
            }
        }
        return new ArrayList<>(names.values());
    }

    // ---- tokens --------------------------------------------------------------------------------

    private void readTokens() {
        LexResult lexed = GrmSyntax.engine().lex(text, "");
        int commentStart = -1;
        int commentEnd = -1;
        for (Token t : lexed.tokens()) {
            SymbolType type = t.type();
            String name = t.name();
            boolean newline = type == SymbolType.TERMINAL && name.equalsIgnoreCase("NewLine");
            boolean inComment = type == SymbolType.COMMENT_START || type == SymbolType.COMMENT_END
                    || type == SymbolType.COMMENT_LINE
                    || t.commentMode() != CommentMode.NONE && !(newline && t.commentMode() == CommentMode.LINE);
            if (inComment) {
                if (commentStart < 0) {
                    commentStart = t.offset();
                }
                commentEnd = t.endOffset();
            } else if (commentStart >= 0 && type != SymbolType.EOF) {
                commentRanges.add(new int[] {commentStart, commentEnd});
                commentStart = -1;
            }
            if (newline ? t.commentMode() == CommentMode.BLOCK : t.commentMode() != CommentMode.NONE) {
                continue;
            }
            if (type == SymbolType.WHITESPACE || type == SymbolType.EOF || type == SymbolType.ERROR
                    || type == SymbolType.COMMENT_START || type == SymbolType.COMMENT_END
                    || type == SymbolType.COMMENT_LINE) {
                continue;
            }
            TokKind kind = newline ? TokKind.NEWLINE : switch (name.toLowerCase(Locale.ROOT)) {
                case "nonterminal" -> TokKind.NONTERMINAL;
                case "setname" -> TokKind.SETNAME;
                case "terminal" -> TokKind.TERMINAL;
                case "setliteral" -> TokKind.SETLITERAL;
                case "parametername" -> TokKind.PARAMETER;
                case "=" -> TokKind.EQUALS;
                case "::=" -> TokKind.RULE_OP;
                case "|" -> TokKind.PIPE;
                case "+" -> TokKind.PLUS;
                case "-" -> TokKind.MINUS;
                default -> TokKind.OTHER;
            };
            toks.add(new Tok(kind, text.substring(t.offset(), t.endOffset()), t.offset(), t.endOffset()));
        }
        if (commentStart >= 0) {
            commentRanges.add(new int[] {commentStart, commentEnd});
        }
    }

    private void splitStatements() {
        Statement current = null;
        Tok previous = null;
        boolean newline = true;
        for (Tok tok : toks) {
            if (tok.kind == TokKind.NEWLINE) {
                newline = true;
                continue;
            }
            boolean continuation = current != null && (!newline || continues(current, previous, tok));
            if (!continuation) {
                current = new Statement();
                statements.add(current);
            }
            current.tokens.add(tok);
            tok.statement = current;
            previous = tok;
            newline = false;
        }
        for (Statement s : statements) {
            classify(s);
        }
    }

    /** Whether a token on a new line goes on with the definition above it. */
    private static boolean continues(Statement current, Tok previous, Tok next) {
        boolean set = current.headKind() == TokKind.SETNAME;
        TokKind after = previous.kind;
        if (after == TokKind.EQUALS || after == TokKind.RULE_OP || after == TokKind.PIPE
                || set && (after == TokKind.PLUS || after == TokKind.MINUS)) {
            return true;
        }
        TokKind k = next.kind;
        return k == TokKind.EQUALS || k == TokKind.RULE_OP || k == TokKind.PIPE
                || set && (k == TokKind.PLUS || k == TokKind.MINUS);
    }

    private static void classify(Statement s) {
        TokKind head = s.headKind();
        int count = 1;
        if (head == TokKind.TERMINAL) {
            while (count < s.tokens.size() && s.tokens.get(count).kind == TokKind.TERMINAL) {
                count++;
            }
        }
        s.headCount = count;
        if (count < s.tokens.size()) {
            TokKind op = s.tokens.get(count).kind;
            if (op == TokKind.EQUALS || op == TokKind.RULE_OP) {
                s.operatorIndex = count;
            }
        }
    }

    // ---- symbols -------------------------------------------------------------------------------

    private void collectSymbols() {
        for (Statement s : statements) {
            boolean defined = s.operatorIndex == s.headCount;
            TokKind head = s.headKind();
            TokKind expectedOp = head == TokKind.NONTERMINAL ? TokKind.RULE_OP : TokKind.EQUALS;
            boolean validHead = defined && s.tokens.get(s.operatorIndex).kind == expectedOp
                    && (head == TokKind.NONTERMINAL || head == TokKind.SETNAME || head == TokKind.TERMINAL);
            int bodyStart = 0;
            if (validHead) {
                bodyStart = s.headCount;
                addHead(s);
            }
            boolean rule = validHead && head == TokKind.NONTERMINAL;
            for (int i = bodyStart; i < s.tokens.size(); i++) {
                Tok t = s.tokens.get(i);
                switch (t.kind) {
                    case NONTERMINAL -> symbols.add(delimited(Kind.NONTERMINAL, t, false));
                    case SETNAME -> addSet(t, false);
                    case TERMINAL -> {
                        if (rule && !t.text.startsWith("'")) {
                            symbols.add(new Symbol(Kind.TERMINAL, t.text, t.start, t.end, t.start, t.end, false));
                        }
                    }
                    default -> { }
                }
            }
        }
    }

    private void addHead(Statement s) {
        Tok first = s.tokens.get(0);
        switch (first.kind) {
            case NONTERMINAL -> symbols.add(delimited(Kind.NONTERMINAL, first, true));
            case SETNAME -> addSet(first, true);
            default -> {
                if (first.text.startsWith("'")) {
                    return;
                }
                Tok last = s.tokens.get(s.headCount - 1);
                StringBuilder name = new StringBuilder();
                for (int i = 0; i < s.headCount; i++) {
                    name.append(i > 0 ? " " : "").append(s.tokens.get(i).text);
                }
                symbols.add(new Symbol(Kind.TERMINAL, name.toString(), first.start, last.end, first.start, last.end, true));
            }
        }
    }

    /** {@code {#65}} and {@code {&41 .. &46}} are character codes, not names of sets, so they are not symbols. */
    private void addSet(Tok t, boolean definition) {
        String inner = t.text.substring(1, t.text.length() - 1).stripLeading();
        if (!inner.startsWith("#") && !inner.startsWith("&")) {
            symbols.add(delimited(Kind.SET, t, definition));
        }
    }

    private static Symbol delimited(Kind kind, Tok t, boolean definition) {
        String inner = t.text.substring(1, t.text.length() - 1);
        return new Symbol(kind, inner, t.start + 1, t.end - 1, t.start, t.end, definition);
    }

    private void collectDefinitions() {
        for (Statement s : statements) {
            boolean defined = s.operatorIndex == s.headCount;
            if (!defined) {
                continue;
            }
            Tok first = s.tokens.get(0);
            Tok last = s.tokens.get(s.tokens.size() - 1);
            Tok operator = s.tokens.get(s.operatorIndex);
            String body = text.substring(operator.end, last.end).strip();
            TokKind head = s.headKind();
            TokKind op = operator.kind;
            if (head == TokKind.PARAMETER && op == TokKind.EQUALS) {
                String name = parameterName(s);
                definitions.add(new Definition(DefinitionKind.PARAMETER, name, first.start, last.end,
                        first.start + 1, first.end - 1, body));
            } else if (head == TokKind.NONTERMINAL && op == TokKind.RULE_OP) {
                definitions.add(new Definition(DefinitionKind.NONTERMINAL, first.text.substring(1, first.text.length() - 1),
                        first.start, last.end, first.start + 1, first.end - 1, body));
            } else if (head == TokKind.SETNAME && op == TokKind.EQUALS) {
                String inner = first.text.substring(1, first.text.length() - 1);
                if (!inner.stripLeading().startsWith("#") && !inner.stripLeading().startsWith("&")) {
                    definitions.add(new Definition(DefinitionKind.SET, inner, first.start, last.end,
                            first.start + 1, first.end - 1, body));
                }
            } else if (head == TokKind.TERMINAL && op == TokKind.EQUALS && !first.text.startsWith("'")) {
                Tok headLast = s.tokens.get(s.headCount - 1);
                StringBuilder name = new StringBuilder();
                for (int i = 0; i < s.headCount; i++) {
                    name.append(i > 0 ? " " : "").append(s.tokens.get(i).text);
                }
                definitions.add(new Definition(DefinitionKind.TERMINAL, name.toString(), first.start, last.end,
                        first.start, headLast.end, body));
            }
        }
    }

    // ---- context for completion ----------------------------------------------------------------

    /** The last token that ends at or before {@code offset}, or null. */
    Tok tokenBefore(int offset) {
        Tok found = null;
        for (Tok t : toks) {
            if (t.kind != TokKind.NEWLINE && t.end <= offset) {
                found = t;
            } else if (t.start >= offset) {
                break;
            }
        }
        return found;
    }

    /** The name of the parameter ({@code Start Symbol}) of a {@code "Name" = value} statement, else null. */
    static String parameterName(Statement s) {
        if (s.headKind() != TokKind.PARAMETER) {
            return null;
        }
        String raw = s.tokens.get(0).text;
        return raw.length() >= 2 ? raw.substring(1, raw.length() - 1) : raw;
    }
}
