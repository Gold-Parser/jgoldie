package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.grmc.ast.BuiltinCharSets;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Definition;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Kind;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Symbol;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Tok;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.TokKind;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.Language;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hover text ({@code textDocument/hover}, Markdown) for what is under the cursor:
 *
 * <ul>
 *   <li>a {@code <nonterminal>}: its rules as written, how often it is used and, if the grammar compiles, its
 *       FIRST and FOLLOW sets;</li>
 *   <li>a {@code {set}}: its definition, or for a built-in set the characters it holds;</li>
 *   <li>a terminal: its definition and uses;</li>
 *   <li>a character code {@code {#65}} or {@code {&41 .. &46}}: the characters it stands for;</li>
 *   <li>a {@code "Parameter"}: what it does.</li>
 * </ul>
 *
 * <p><b>Decision:</b> FIRST and FOLLOW come from the last successful compile of the same text; while the grammar
 * has errors they are left out and the rest of the hover still shows.
 */
public final class HoverProvider {
    private static final int MAX_SOURCE_LINES = 12;
    private static final int MAX_RANGES = 8;
    private static final int MAX_LISTED_SYMBOLS = 20;
    private static final Pattern CODE_ITEM = Pattern.compile(
            "\\s*([#&])\\s*([0-9A-Fa-f]+)\\s*(?:\\.\\.\\s*([#&])\\s*([0-9A-Fa-f]+)\\s*)?");

    private static final Map<String, String> PARAMETERS = Map.of(
            "name", "The name of the language.",
            "version", "The version of the language.",
            "author", "Who wrote the grammar.",
            "about", "A description of the grammar. Several lines can be joined with `|`.",
            "start symbol", "The nonterminal the whole input must be derived from.",
            "case sensitive", "`True` if the lexer tells upper and lower case apart (default `False`).",
            "character mapping", "`Unicode`, or `Windows-1252` / `ANSI` (the default), which decides the characters of the built-in sets.",
            "auto whitespace", "`True` (default) adds a `Whitespace` terminal if the grammar defines none; `False` does not.",
            "virtual terminals", "Terminals that no pattern matches; a lexer extension produces them (indentation, for example).");

    /** @param language the compiled grammar of the same text, or null if it did not compile */
    public Optional<Map<String, Object>> hover(GrammarDocument doc, int offset, Language language) {
        Symbol symbol = doc.symbolAt(offset);
        if (symbol != null) {
            return Optional.of(result(doc, symbol.tokenStart(), symbol.tokenEnd(), forSymbol(doc, symbol, language)));
        }
        Tok token = doc.tokenAt(offset);
        if (token == null) {
            return Optional.empty();
        }
        if (token.kind == TokKind.SETNAME) {
            String inner = token.text.substring(1, token.text.length() - 1);
            String text = describeCharCodes(inner);
            return text == null ? Optional.empty() : Optional.of(result(doc, token.start, token.end, text));
        }
        if (token.kind == TokKind.PARAMETER) {
            String name = token.text.substring(1, token.text.length() - 1);
            String description = PARAMETERS.get(name.toLowerCase(Locale.ROOT));
            return description == null ? Optional.empty()
                    : Optional.of(result(doc, token.start, token.end, "**Parameter** `" + name + "`\n\n" + description));
        }
        return Optional.empty();
    }

    private static Map<String, Object> result(GrammarDocument doc, int start, int end, String markdown) {
        return Json.obj("contents", Json.obj("kind", "markdown", "value", markdown),
                "range", doc.positions().range(start, end));
    }

    // ---- names ---------------------------------------------------------------------------------

    private String forSymbol(GrammarDocument doc, Symbol symbol, Language language) {
        StringBuilder md = new StringBuilder();
        List<Symbol> occurrences = doc.occurrencesOf(symbol);
        long uses = occurrences.stream().filter(s -> !s.definition()).count();
        List<Definition> definitions = new ArrayList<>();
        for (Symbol s : occurrences) {
            if (s.definition()) {
                Definition d = doc.definitionOf(s);
                if (d != null) {
                    definitions.add(d);
                }
            }
        }
        String kind = switch (symbol.kind()) {
            case NONTERMINAL -> "Nonterminal";
            case SET -> definitions.isEmpty() && BuiltinCharSets.createTable().contains(symbol.name())
                    ? "Built-in set" : "Set";
            case TERMINAL -> "Terminal";
        };
        md.append("**").append(kind).append("** `").append(show(symbol)).append("`\n\n");
        if (definitions.isEmpty()) {
            if (symbol.kind() == Kind.SET && BuiltinCharSets.createTable().contains(symbol.name())) {
                md.append(describeSet(BuiltinCharSets.createTable().get(symbol.name()))).append("\n\n");
            } else {
                md.append("*Not defined in this file.*\n\n");
            }
        } else {
            md.append("```\n");
            int lines = 0;
            for (Definition d : definitions) {
                for (String line : doc.sourceOf(d).split("\\R")) {
                    if (lines++ < MAX_SOURCE_LINES) {
                        md.append(line.stripTrailing()).append('\n');
                    }
                }
            }
            if (lines > MAX_SOURCE_LINES) {
                md.append("…\n");
            }
            md.append("```\n\n");
        }
        md.append("Used ").append(uses).append(uses == 1 ? " time" : " times").append('.');
        if (symbol.kind() == Kind.NONTERMINAL && language != null) {
            firstAndFollow(md, symbol.name(), language);
        }
        return md.toString();
    }

    private static String show(Symbol s) {
        return switch (s.kind()) {
            case NONTERMINAL -> "<" + s.name() + ">";
            case SET -> "{" + s.name() + "}";
            case TERMINAL -> s.name();
        };
    }

    private static void firstAndFollow(StringBuilder md, String name, Language language) {
        FirstFollowSets sets = new FirstFollowSets(language);
        int index = sets.indexOf(name);
        if (index < 0) {
            return;
        }
        md.append("\n\n**First:** ").append(list(sets.first(index)));
        if (sets.isNullable(index)) {
            md.append(" (can be empty)");
        }
        md.append("\n\n**Follow:** ").append(list(sets.follow(index)));
    }

    private static String list(Set<String> names) {
        if (names.isEmpty()) {
            return "*none*";
        }
        List<String> shown = new ArrayList<>();
        for (String n : names) {
            if (shown.size() == MAX_LISTED_SYMBOLS) {
                shown.add("…");
                break;
            }
            shown.add(n.equals(FirstFollowSets.END) ? "*" + n + "*" : "`" + n + "`");
        }
        return String.join(", ", shown);
    }

    // ---- character sets and codes --------------------------------------------------------------

    /** The size and the first ranges of a set, as code points. */
    static String describeSet(CharSet set) {
        StringBuilder sb = new StringBuilder(set.size() + (set.size() == 1 ? " character: " : " characters: "));
        List<CharSet.Range> ranges = set.ranges();
        for (int i = 0; i < ranges.size() && i < MAX_RANGES; i++) {
            CharSet.Range r = ranges.get(i);
            sb.append(i > 0 ? ", " : "").append(r.start() == r.end() ? point(r.start())
                    : point(r.start()) + "–" + point(r.end()));
        }
        if (ranges.size() > MAX_RANGES) {
            sb.append(", …");
        }
        return sb.toString();
    }

    private static String point(int cp) {
        if (cp < 0 || cp > Character.MAX_CODE_POINT) {
            throw new IllegalArgumentException("code point " + cp);
        }
        String code = String.format("U+%04X", cp);
        return Character.isISOControl(cp) || Character.isWhitespace(cp) || cp > 0xFFFF || Character.isSurrogate((char) cp)
                ? code : code + " `" + new String(Character.toChars(cp)) + "`";
    }

    /** {@code #65}, {@code &41 .. &46}, or a comma separated list of those; null if it is not a character code. */
    static String describeCharCodes(String inner) {
        if (!inner.stripLeading().startsWith("#") && !inner.stripLeading().startsWith("&")) {
            return null;
        }
        List<String> parts = new ArrayList<>();
        try {
            collectCodes(inner, parts);
        } catch (IllegalArgumentException e) {
            return "**Character code** `{" + inner.strip() + "}`\n\n*Not a valid character code.*";
        }
        return "**Character code** `{" + inner.strip() + "}`\n\n" + String.join(", ", parts);
    }

    private static void collectCodes(String inner, List<String> parts) {
        for (String item : inner.split(",", -1)) {
            Matcher m = CODE_ITEM.matcher(item);
            if (!m.matches()) {
                throw new IllegalArgumentException(item);
            }
            int first = Integer.parseInt(m.group(2), m.group(1).equals("#") ? 10 : 16);
            if (m.group(3) == null) {
                parts.add(point(first));
            } else {
                int last = Integer.parseInt(m.group(4), m.group(3).equals("#") ? 10 : 16);
                parts.add(point(Math.min(first, last)) + " to " + point(Math.max(first, last)));
            }
        }
    }
}
