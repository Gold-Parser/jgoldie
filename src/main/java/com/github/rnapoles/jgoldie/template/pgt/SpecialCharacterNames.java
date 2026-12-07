package com.github.rnapoles.jgoldie.template.pgt;

import java.util.HashMap;
import java.util.Map;

/**
 * The words used in identifiers for punctuation characters, so that the terminal {@code '+'} becomes
 * {@code Symbol_Plus}. This table matches {@code BuilderUtility.CharNameShort} in the GOLD Parser Builder's
 * own source (read from the project's decompiled reference, {@code ProgramTemplate.cs} / {@code BuilderUtility.cs}):
 * every ASCII punctuation character the Builder gives a name to is listed here with that exact spelling,
 * including several this file previously had wrong ({@code Apost}, not {@code Apos}; {@code LParen} and
 * {@code RParen}, not {@code Lparan}/{@code Rparan}; {@code LBracket}/{@code RBracket}, not
 * {@code Lbracket}/{@code Rbracket}; {@code LBrace}/{@code RBrace}, not {@code Lbrace}/{@code Rbrace};
 * {@code Accent}, not {@code Accentgrave}).
 *
 * <p>{@code Space} and {@code UScore} are included for completeness (the Builder's switch defines them), even
 * though {@link IdentifierGenerator}'s own word-splitting already treats a space or underscore as separating
 * two words rather than ever asking this table to name one.
 */
public final class SpecialCharacterNames {
    private static final Map<Integer, String> NAMES = new HashMap<>();

    static {
        String[][] pairs = {
            {" ", "Space"}, {"!", "Exclam"}, {"\"", "Quote"}, {"#", "Num"}, {"$", "Dollar"}, {"%", "Percent"},
            {"&", "Amp"}, {"'", "Apost"}, {"(", "LParen"}, {")", "RParen"}, {"*", "Times"}, {"+", "Plus"},
            {",", "Comma"}, {"-", "Minus"}, {".", "Dot"}, {"/", "Div"}, {":", "Colon"}, {";", "Semi"},
            {"<", "Lt"}, {"=", "Eq"}, {">", "Gt"}, {"?", "Question"}, {"@", "At"}, {"[", "LBracket"},
            {"\\", "Backslash"}, {"]", "RBracket"}, {"^", "Caret"}, {"_", "UScore"}, {"`", "Accent"},
            {"{", "LBrace"}, {"|", "Pipe"}, {"}", "RBrace"}, {"~", "Tilde"},
        };
        for (String[] pair : pairs) {
            NAMES.put(pair[0].codePointAt(0), pair[1]);
        }
    }

    private SpecialCharacterNames() {}

    /**
     * A word for the character. The Builder's own table only names ASCII punctuation; anything else
     * (including every non-ASCII character) is passed through unchanged, exactly as {@code CharNameShort}'s
     * {@code default} case returns the character itself rather than inventing a name for it.
     */
    public static String of(int codePoint) {
        String name = NAMES.get(codePoint);
        return name != null ? name : new String(Character.toChars(codePoint));
    }
}
