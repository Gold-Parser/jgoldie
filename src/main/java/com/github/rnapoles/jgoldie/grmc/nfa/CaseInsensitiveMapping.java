package com.github.rnapoles.jgoldie.grmc.nfa;

/** Treats upper- and lower-case forms of a letter as the same character. */
public final class CaseInsensitiveMapping implements CharacterMapping {

    @Override
    public int counterpart(int codePoint) {
        int other;
        if (Character.isLowerCase(codePoint)) {
            other = Character.toUpperCase(codePoint);
        } else if (Character.isUpperCase(codePoint)) {
            other = Character.toLowerCase(codePoint);
        } else {
            return NONE;
        }
        return other == codePoint ? NONE : other;
    }
}
