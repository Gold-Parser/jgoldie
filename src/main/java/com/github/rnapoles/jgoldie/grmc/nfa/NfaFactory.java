package com.github.rnapoles.jgoldie.grmc.nfa;

import com.github.rnapoles.jgoldie.grmc.ast.CharSetResolver;
import com.github.rnapoles.jgoldie.grmc.ast.RegexAst;
import com.github.rnapoles.jgoldie.grmc.ast.RegexItem;
import com.github.rnapoles.jgoldie.grmc.ast.RegexSequence;
import com.github.rnapoles.jgoldie.model.CharSet;

/** Builds NFA fragments from regular expressions. */
public final class NfaFactory {
    private final CharSetResolver charSets;

    public NfaFactory(CharSetResolver charSets) {
        this.charSets = charSets;
    }

    public NfaFragment build(RegexAst regex) {
        NfaFragment result = NfaFragment.EMPTY;
        for (RegexSequence sequence : regex.alternatives()) {
            result = NfaFragment.alternative(result, build(sequence));
        }
        return result;
    }

    private NfaFragment build(RegexSequence sequence) {
        NfaFragment result = NfaFragment.EMPTY;
        for (RegexItem item : sequence.items()) {
            result = NfaFragment.serial(result, build(item));
        }
        return result;
    }

    private NfaFragment build(RegexItem item) {
        NfaFragment atom = switch (item.atom()) {
            case RegexItem.Atom.Group group -> build(group.regex());
            case RegexItem.Atom.SetLiteral literal -> oneOf(CharSet.of(literal.chars()), "");
            case RegexItem.Atom.SetName name -> oneOf(charSets.resolve(name.name(), name.at()), name.name());
            case RegexItem.Atom.Literal literal -> string(literal.text());
        };
        return atom.repeated(item.kleene());
    }

    /** A fragment with one edge per character of the set. */
    private static NfaFragment oneOf(CharSet set, String charSetName) {
        NfaFragment fragment = NfaFragment.open();
        for (int codePoint : set.toCodePoints()) {
            fragment.start().addEdge(new NfaEdge(fragment.end(), codePoint, charSetName));
        }
        return fragment;
    }

    /** A chain of states matching the text exactly. */
    private static NfaFragment string(String text) {
        int[] codePoints = text.codePoints().toArray();
        if (codePoints.length == 0) {
            return NfaFragment.EMPTY;
        }
        NfaFragment fragment = NfaFragment.closed(codePoints[0]);
        NfaState end = fragment.end();
        for (int i = 1; i < codePoints.length; i++) {
            NfaState next = new NfaState();
            end.addEdge(NfaEdge.on(next, codePoints[i]));
            end = next;
        }
        return new NfaFragment(fragment.start(), end);
    }
}
