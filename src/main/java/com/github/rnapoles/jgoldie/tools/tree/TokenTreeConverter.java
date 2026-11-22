package com.github.rnapoles.jgoldie.tools.tree;

import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.NonTerminalToken;
import com.github.rnapoles.jgoldie.token.TerminalToken;
import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.token.TokenVisitor;

/** Converts tokens to {@link TreeNode}s (a {@link TokenVisitor}). */
public final class TokenTreeConverter {

    private TokenTreeConverter() {}

    public static TreeNode convert(Token token) {
        return convert(token, 0);
    }

    public static TreeNode convert(Token token, int index) {
        return token.accept(new NodeBuilder(index));
    }

    private record NodeBuilder(int index) implements TokenVisitor<TreeNode> {

        @Override
        public TreeNode visitTerminal(TerminalToken token) {
            return describe(token);
        }

        @Override
        public TreeNode visitNonTerminal(NonTerminalToken token) {
            TreeNode node = describe(token);
            for (int i = 0; i < token.length(); i++) {
                node.child(convert(token.child(i), i));
            }
            return node;
        }

        private TreeNode describe(Token token) {
            return new TreeNode("%d: %s".formatted(index, token.name()))
                    .attribute("srcIndexStart", token.srcIndexStart())
                    .attribute("srcLength", token.srcLength())
                    .attribute("line", token.line())
                    .attribute("type", token.typeName())
                    .attribute("symbol", token.name())
                    .attribute("commentMode", token.commentMode().name())
                    .attribute("isTerminal", token.type() != SymbolType.NON_TERMINAL);
        }
    }
}
