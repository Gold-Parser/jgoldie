package com.github.rnapoles.jgoldie.grmc.ast;

import java.util.List;

/** A terminal's regular expression: alternatives of sequences of repeated items. */
public record RegexAst(List<RegexSequence> alternatives) {
    public RegexAst {
        alternatives = List.copyOf(alternatives);
    }

    /** True if any item can repeat unboundedly (used to prioritise terminals that cannot). */
    public boolean hasKleeneMany() {
        return alternatives.stream().anyMatch(RegexSequence::hasKleeneMany);
    }

    /** A regex matching one literal string. */
    public static RegexAst literal(String text) {
        return single(new RegexItem(new RegexItem.Atom.Literal(text), Kleene.ONE));
    }

    /** A regex matching one or more characters of the named set. */
    public static RegexAst oneOrMoreOf(String charSetName) {
        return single(new RegexItem(new RegexItem.Atom.SetName(charSetName), Kleene.ONE_OR_MORE));
    }

    private static RegexAst single(RegexItem item) {
        return new RegexAst(List.of(new RegexSequence(List.of(item))));
    }
}
