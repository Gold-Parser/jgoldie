package com.github.rnapoles.jgoldie.model;


/**
 * The text behind {@code %Description%}, written the way the grammar writes the symbol or rule:
 * {@code <Exp>}, {@code Id}, {@code '+'}, {@code (EOF)}, and {@code <Exp> ::= Id '+' <Exp>}.
 */
public final class SymbolDescriptions {

    private SymbolDescriptions() {}

    /** The symbol's name without the angle brackets that mark non-terminals. */
    public static String plainName(Symbol symbol) {
        String name = symbol.name();
        boolean bracketed = symbol.type() == SymbolType.NON_TERMINAL && name.length() >= 2
                && name.startsWith("<") && name.endsWith(">");
        return bracketed ? name.substring(1, name.length() - 1) : name;
    }

    public static String of(Symbol symbol) {
        return switch (symbol.type()) {
            case NON_TERMINAL -> "<" + plainName(symbol) + ">";
            case TERMINAL -> terminal(symbol.name());
            case EOF, ERROR, WHITESPACE, COMMENT_START, COMMENT_END, COMMENT_LINE -> "(" + symbol.name() + ")";
        };
    }

    public static String of(Language language, Rule rule) {
        StringBuilder sb = new StringBuilder(of(language.symbol(rule.symbolIndex()))).append(" ::=");
        for (int index : rule.subSymbolIndices()) {
            sb.append(' ').append(of(language.symbol(index)));
        }
        return sb.toString();
    }

    /** Terminals are written bare when the grammar language allows it, and in single quotes otherwise. */
    private static String terminal(String name) {
        return isBare(name) ? name : "'" + name.replace("'", "''") + "'";
    }

    private static boolean isBare(String name) {
        if (name.isEmpty() || !isAsciiLetter(name.charAt(0))) {
            return false;
        }
        for (int i = 1; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(isAsciiLetter(c) || (c >= '0' && c <= '9') || c == '_' || c == '.' || c == '-')) {
                return false;
            }
        }
        return true;
    }

    private static boolean isAsciiLetter(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }
}
