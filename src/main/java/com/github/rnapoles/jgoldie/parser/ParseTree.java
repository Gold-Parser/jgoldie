package com.github.rnapoles.jgoldie.parser;

import com.github.rnapoles.jgoldie.token.Token;
import java.util.List;

/** The result of a successful parse: the root token and the ids of the rules reduced, in order. */
public record ParseTree(Token root, List<Integer> rulesUsed) {
    public ParseTree {
        rulesUsed = List.copyOf(rulesUsed);
    }
}
