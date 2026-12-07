package com.github.rnapoles.jgoldie.template.pgt;

import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolDescriptions;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Creates the identifiers behind {@code %ID%}: {@code <prefix><sep><word><sep><word>...}.
 *
 * <ul>
 *   <li>A symbol's words come from its name: runs of letters and digits are words, spaces and underscores
 *       separate words, and a run of other characters becomes one word of their names ({@code '-'} gives
 *       {@code Minus}, {@code '--'} gives {@code Minusminus}).
 *   <li>A rule's words are those of its head followed by those of each <em>terminal</em> in its body, so
 *       {@code <Exp> ::= Id '+' <Exp>} is {@code Rule_Exp_Id_Plus}; with {@code ##ID-USE-RULE-BODY False}
 *       ({@link IdentifierSettings#useRuleBody()}) only the head counts, giving {@code Rule_Exp}, {@code Rule_Exp2}...
 *   <li>Identifiers must be unique among those sharing a prefix; a clash gets a number appended
 *       ({@code Rule_Stms} then {@code Rule_Stms2}). Symbols are named before rules.
 * </ul>
 */
public final class IdentifierGenerator {

    private IdentifierGenerator() {}

    /** Generates the identifier of every symbol and rule of the language. */
    public static Identifiers generate(Language language, IdentifierSettings settings) {
        Map<String, Set<String>> usedByPrefix = new HashMap<>();

        List<String> symbolIds = new ArrayList<>(language.symbols().size());
        for (Symbol symbol : language.symbols()) {
            symbolIds.add(unique(build(settings, settings.symbolPrefix(), wordsOf(symbol)),
                    usedByPrefix.computeIfAbsent(settings.symbolPrefix().toLowerCase(Locale.ROOT), k -> new HashSet<>())));
        }
        List<String> ruleIds = new ArrayList<>(language.rules().size());
        for (Rule rule : language.rules()) {
            ruleIds.add(unique(build(settings, settings.rulePrefix(), wordsOf(language, rule, settings.useRuleBody())),
                    usedByPrefix.computeIfAbsent(settings.rulePrefix().toLowerCase(Locale.ROOT), k -> new HashSet<>())));
        }
        return new Identifiers(symbolIds, ruleIds);
    }

    private static List<String> wordsOf(Symbol symbol) {
        return words(plainName(symbol));
    }

    private static List<String> wordsOf(Language language, Rule rule, boolean useBody) {
        List<String> words = new ArrayList<>(wordsOf(language.symbol(rule.symbolIndex())));
        if (!useBody) {
            return words;
        }
        for (int index : rule.subSymbolIndices()) {
            Symbol symbol = language.symbol(index);
            if (symbol.type() != SymbolType.NON_TERMINAL) {
                words.addAll(wordsOf(symbol));
            }
        }
        return words;
    }

    /** The symbol's name without the angle brackets that mark non-terminals. */
    public static String plainName(Symbol symbol) {
        return SymbolDescriptions.plainName(symbol);
    }

    /** The words an identifier for {@code name} is made of (before capitalisation). */
    public static List<String> words(String name) {
        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        StringBuilder special = new StringBuilder();

        for (int i = 0; i < name.length(); ) {
            int cp = name.codePointAt(i);
            i += Character.charCount(cp);
            if (isAsciiLetterOrDigit(cp)) {
                flush(special, words);
                word.appendCodePoint(cp);
            } else if (Character.isWhitespace(cp) || cp == '_') {
                flush(word, words);
                flush(special, words);
            } else {
                flush(word, words);
                special.append(SpecialCharacterNames.of(cp));
            }
        }
        flush(word, words);
        flush(special, words);
        return words;
    }

    private static boolean isAsciiLetterOrDigit(int cp) {
        return (cp >= 'a' && cp <= 'z') || (cp >= 'A' && cp <= 'Z') || (cp >= '0' && cp <= '9');
    }

    private static void flush(StringBuilder pending, List<String> words) {
        if (pending.length() > 0) {
            words.add(pending.toString());
            pending.setLength(0);
        }
    }

    private static String build(IdentifierSettings settings, String prefix, List<String> words) {
        List<String> parts = new ArrayList<>();
        if (!prefix.isEmpty()) {
            parts.add(settings.idCase().apply(prefix, true));
        }
        for (String word : words) {
            parts.add(settings.idCase().apply(word, parts.isEmpty()));
        }
        String id = String.join(settings.separator(), parts);
        if (id.isEmpty() || !(Character.isLetter(id.charAt(0)) || id.charAt(0) == '_')) {
            id = "_" + id; // identifiers must not start with a digit
        }
        return id;
    }

    private static String unique(String id, Set<String> used) {
        String candidate = id;
        for (int n = 2; !used.add(candidate.toLowerCase(Locale.ROOT)); n++) {
            candidate = id + n;
        }
        return candidate;
    }
}
