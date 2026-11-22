package com.github.rnapoles.jgoldie.grmc.ast;

import com.github.rnapoles.jgoldie.grmc.Diagnostics;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.Optional;

/**
 * Turns a set name from a grammar ({@code Letter}, {@code &41}, {@code #65..#70}...) into a {@link CharSet}.
 * Problems are reported to {@link Diagnostics} (located at the grammar's root token) and yield an empty set.
 */
public final class CharSetResolver {
    private final NameTable<CharSet> definedSets;
    private final Diagnostics diagnostics;
    private final Token errorLocation;

    public CharSetResolver(NameTable<CharSet> definedSets, Diagnostics diagnostics, Token errorLocation) {
        this.definedSets = definedSets;
        this.diagnostics = diagnostics;
        this.errorLocation = errorLocation;
    }

    public CharSet resolve(String name) {
        if (isCharCode(name)) {
            return parseCharCode(name);
        }
        CharSet set = definedSets.get(name);
        if (set != null) {
            return set;
        }
        diagnostics.error(errorLocation, "Character set is not defined: '%s'".formatted(name));
        return CharSet.EMPTY;
    }

    private static boolean isCharCode(String name) {
        String trimmed = name.stripLeading();
        return !trimmed.isEmpty() && (trimmed.charAt(0) == '#' || trimmed.charAt(0) == '&');
    }

    /** Parses {@code #65}, {@code &41}, or a range of those joined by {@code ..}. */
    private CharSet parseCharCode(String text) {
        int dots = text.indexOf("..");
        if (dots >= 0 && text.length() - dots > 2) {
            Optional<Integer> first = parseCodePart(text.substring(0, dots));
            Optional<Integer> last = parseCodePart(text.substring(dots + 2));
            if (first.isPresent() && last.isPresent()) {
                return CharSet.ofRange(Math.min(first.get(), last.get()), Math.max(first.get(), last.get()));
            }
            diagnostics.error(errorLocation, "Invalid character range: '%s'".formatted(text));
            return CharSet.EMPTY;
        }
        Optional<Integer> single = parseCodePart(text);
        if (single.isPresent()) {
            return CharSet.ofCodePoints(single.get());
        }
        diagnostics.error(errorLocation, "Invalid character constant: '%s'".formatted(text));
        return CharSet.EMPTY;
    }

    private static Optional<Integer> parseCodePart(String part) {
        String text = part.strip();
        int radix;
        if (text.startsWith("#")) {
            radix = 10;
        } else if (text.startsWith("&")) {
            radix = 16;
        } else {
            return Optional.empty();
        }
        text = text.substring(1).strip();
        for (int i = 0; i < text.length(); i++) {
            if (Character.digit(text.charAt(i), radix) < 0 || text.charAt(i) > 'f') {
                return Optional.empty();
            }
        }
        try {
            int value = Integer.parseInt(text, radix);
            return value >= 0 && value <= 0xFFFF ? Optional.of(value) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
