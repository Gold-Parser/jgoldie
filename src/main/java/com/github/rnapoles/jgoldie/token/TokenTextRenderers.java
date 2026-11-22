package com.github.rnapoles.jgoldie.token;

import com.github.rnapoles.jgoldie.model.SymbolType;

/** The text-rendering strategies behind {@link TokenToStringMode}. */
final class TokenTextRenderers {

    private TokenTextRenderers() {}

    private static String significantContent(TerminalToken token) {
        return token.type() == SymbolType.TERMINAL ? token.content() : "";
    }

    static final class Compact implements TokenVisitor<String> {
        @Override
        public String visitTerminal(TerminalToken token) {
            return significantContent(token);
        }

        @Override
        public String visitNonTerminal(NonTerminalToken token) {
            StringBuilder sb = new StringBuilder();
            for (Token child : token.children()) {
                sb.append(child.accept(this));
            }
            return sb.toString();
        }
    }

    static final class CompactWithSpaces implements TokenVisitor<String> {
        @Override
        public String visitTerminal(TerminalToken token) {
            return significantContent(token);
        }

        @Override
        public String visitNonTerminal(NonTerminalToken token) {
            StringBuilder sb = new StringBuilder();
            for (Token child : token.children()) {
                String text = child.accept(this);
                if (text.isEmpty()) {
                    continue;
                }
                if (!sb.isEmpty()) {
                    sb.append(' ');
                }
                sb.append(text);
            }
            return sb.toString();
        }
    }

    static final class Smart implements TokenVisitor<String> {
        @Override
        public String visitTerminal(TerminalToken token) {
            return significantContent(token);
        }

        @Override
        public String visitNonTerminal(NonTerminalToken token) {
            StringBuilder sb = new StringBuilder();
            for (Token child : token.children()) {
                String text = child.accept(this);
                if (text.isEmpty()) {
                    continue;
                }
                if (!sb.isEmpty() && isWordChar(text.charAt(0)) && isWordChar(sb.charAt(sb.length() - 1))) {
                    sb.append(' ');
                }
                sb.append(text);
            }
            return sb.toString();
        }

        private static boolean isWordChar(char c) {
            return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_';
        }
    }

    static final class Full implements TokenVisitor<String> {
        @Override
        public String visitTerminal(TerminalToken token) {
            return token.content();
        }

        @Override
        public String visitNonTerminal(NonTerminalToken token) {
            StringBuilder sb = new StringBuilder();
            for (Token child : token.children()) {
                sb.append(child.accept(this));
            }
            return sb.toString();
        }
    }
}
