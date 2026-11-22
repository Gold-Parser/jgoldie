package com.github.rnapoles.jgoldie.grmc.ast;

import com.github.rnapoles.jgoldie.grmc.Diagnostics;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Extracts the plain text meant by name-like tokens of a grammar file ({@code "Name"}, {@code <Rule>},
 * {@code {Set}}, {@code 'literal'}, {@code [chars]}) and warns about names that are likely to cause trouble.
 */
final class GrammarTextReader {
    private static final CharSet ALL_WHITESPACE = BuiltinCharSets.createTable().get("All Whitespace");

    private final Diagnostics diagnostics;
    private final Map<Integer, Function<Token, String>> compositeRules = new HashMap<>();

    GrammarTextReader(Language grm, Diagnostics diagnostics) {
        this.diagnostics = diagnostics;

        Function<Token, String> joinFirstAndLast = t -> text(t.child(0)) + " " + text(t.child(t.length() - 1));
        Function<Token, String> firstOnly = t -> text(t.child(0));
        compositeRules.put(grm.ruleIdOf("<Terminal Name>", "<Terminal Name>", "Terminal"), joinFirstAndLast);
        compositeRules.put(grm.ruleIdOf("<Terminal Name>", "Terminal"), firstOnly);
        compositeRules.put(grm.ruleIdOf("<Parameter Body>", "<Parameter Body>", "<nl opt>", "|", "<Parameter Items>"),
                joinFirstAndLast);
        compositeRules.put(grm.ruleIdOf("<Parameter Body>", "<Parameter Items>"), firstOnly);
        compositeRules.put(grm.ruleIdOf("<Parameter Items>", "<Parameter Items>", "<Parameter Item>"), joinFirstAndLast);
        compositeRules.put(grm.ruleIdOf("<Parameter Items>", "<Parameter Item>"), firstOnly);
        for (String item : new String[] {"ParameterName", "Terminal", "SetLiteral", "SetName", "Nonterminal"}) {
            compositeRules.put(grm.ruleIdOf("<Parameter Item>", item), firstOnly);
        }
    }

    /** The text a token stands for, with its delimiters removed. */
    String text(Token token) {
        return switch (token.name()) {
            case "ParameterName", "Nonterminal", "SetName" -> {
                String inner = token.toString().substring(1, token.toString().length() - 1);
                validateName(token, inner);
                yield inner;
            }
            case "SetLiteral" -> setLiteralChars(token.toString());
            case "Terminal" -> terminalName(token);
            default -> {
                Function<Token, String> rule = compositeRules.get(token.ruleId());
                if (rule == null) {
                    throw new IllegalStateException("Unhandled token: " + token.name());
                }
                yield rule.apply(token);
            }
        };
    }

    /** Warns about names with leading/trailing, unusual or doubled whitespace. */
    void validateName(Token location, String name) {
        String stripped = name.strip();
        if (!name.equals(stripped)) {
            diagnostics.warning(location, "Names with leading/trailing whitespace can lead to bugs: " + location);
        }
        boolean otherWhitespace = stripped.codePoints().anyMatch(ch -> ch != ' ' && ALL_WHITESPACE.matches(ch));
        if (otherWhitespace) {
            diagnostics.warning(location,
                    "Names with any whitespace other than the space character can lead to bugs: " + location);
        }
        if (stripped.contains("  ")) {
            diagnostics.warning(location, "Names with consecutive spaces can lead to bugs: " + location);
        }
    }

    /** Content of a {@code [...]} literal: a {@code '} starts or ends a quoted run, and {@code ''} is a quote. */
    private static String setLiteralChars(String raw) {
        String content = raw.substring(1, raw.length() - 1);
        StringBuilder result = new StringBuilder();
        boolean inQuote = false;
        boolean justOpenedQuote = false;
        for (int i = 0; i < content.length(); i++) {
            char ch = content.charAt(i);
            if (ch == '\'') {
                if (inQuote) {
                    if (justOpenedQuote) {
                        result.append('\'');
                    }
                    inQuote = false;
                    justOpenedQuote = false;
                } else {
                    inQuote = true;
                    justOpenedQuote = true;
                }
            } else {
                result.append(ch);
                justOpenedQuote = false;
            }
        }
        return result.toString();
    }

    private String terminalName(Token token) {
        String str = token.toString();
        if (str.length() > 2 && str.charAt(0) == '\'' && str.charAt(str.length() - 1) == '\'') {
            String inner = str.substring(1, str.length() - 1);
            if (inner.indexOf('\'') < 0) {
                str = inner;
            }
        }
        if (str.equals("''")) {
            str = "'";
        }
        validateName(token, str);
        return str;
    }
}
