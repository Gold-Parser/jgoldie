package com.github.rnapoles.jgoldie.grmc.ast;

/** One element of a regex sequence: an atom and how often it repeats. */
public record RegexItem(Atom atom, Kleene kleene) {

    /** What an item matches. */
    public sealed interface Atom {
        /** A parenthesised sub-expression. */
        record Group(RegexAst regex) implements Atom {}

        /** Any one character of an inline set, e.g. {@code [abc]}. */
        record SetLiteral(String chars) implements Atom {}

        /** Any one character of a named set, e.g. {@code {Letter}}. */
        record SetName(String name) implements Atom {}

        /** An exact string, e.g. {@code 'while'}. */
        record Literal(String text) implements Atom {}
    }

    public boolean hasKleeneMany() {
        if (kleene.repeats()) {
            return true;
        }
        return atom instanceof Atom.Group group && group.regex().hasKleeneMany();
    }
}
