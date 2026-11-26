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
        return resolve(name, null);
    }

    /** As {@link #resolve(String)}; problems are located at {@code at} (the set's name in the grammar) if given. */
    public CharSet resolve(String name, Token at) {
        Token where = at != null ? at : errorLocation;
        if (isCharCode(name)) {
            return parseCharCode(name, where);
        }
        CharSet set = definedSets.get(name);
        if (set != null) {
            return set;
        }
        diagnostics.error(where, "Character set is not defined: '%s'".formatted(name));
        return CharSet.EMPTY;
    }

    private static boolean isCharCode(String name) {
        String trimmed = name.stripLeading();
        return !trimmed.isEmpty() && (trimmed.charAt(0) == '#' || trimmed.charAt(0) == '&');
    }

    /**
     * Parses {@code #65}, {@code &41}, a range of those joined by {@code ..}, or a comma-separated list of
     * them such as {@code &09, &0A, #32 .. #40}, whose set is the union of its items.
     */
    private CharSet parseCharCode(String text, Token where) {
        if (text.indexOf(',') < 0) {
            return parseCodeItem(text, where);
        }
        CharSet union = CharSet.EMPTY;
        for (String item : text.split(",", -1)) {
            if (item.isBlank()) {
                diagnostics.error(where, "Invalid character constant: '%s'\nEmpty item in the list".formatted(text));
                return CharSet.EMPTY;
            }
            union = union.union(parseCodeItem(item, where));
        }
        return union;
    }

    /** One code or one range. */
    private CharSet parseCodeItem(String text, Token where) {
        int dots = text.indexOf("..");
        if (dots >= 0 && text.length() - dots > 2) {
            Optional<Integer> first = parseCodePart(text.substring(0, dots));
            Optional<Integer> last = parseCodePart(text.substring(dots + 2));
            if (first.isPresent() && last.isPresent()) {
                return CharSet.ofRange(Math.min(first.get(), last.get()), Math.max(first.get(), last.get()));
            }
            diagnostics.error(where, "Invalid character range: '%s'".formatted(text));
            return CharSet.EMPTY;
        }
        Optional<Integer> single = parseCodePart(text);
        if (single.isPresent()) {
            if (!isValidCode(single.get())) {
                return outOfRange(text, where);
            }
            return CharSet.ofCodePoints(single.get());
        }
        diagnostics.error(where, "Invalid character constant: '%s'".formatted(text));
        return CharSet.EMPTY;
    }

    /**
     * The documented values of a single character code: 1 to 55295 (&D7FF) and 56320 (&DC00) to 65519 (&FFEF).
     * Ranges are not limited this way: real grammars write {@code {&20 .. &FFFF}}.
     */
    static boolean isValidCode(int code) {
        return code >= 1 && code <= 0xD7FF || code >= 0xDC00 && code <= 0xFFEF;
    }

    private CharSet outOfRange(String text, Token where) {
        diagnostics.error(where, ("Character code out of range: '%s'\n"
                + "Must be #1 to #55295 or #56320 to #65519 (&1 to &D7FF or &DC00 to &FFEF)").formatted(text.strip()));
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
