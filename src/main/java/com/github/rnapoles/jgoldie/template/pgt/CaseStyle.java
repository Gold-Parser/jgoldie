package com.github.rnapoles.jgoldie.template.pgt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

/**
 * Ways of re-capitalising text, one per Pebble filter ({@link #filterName()}). Each constant is a strategy;
 * supporting another style means adding another constant.
 *
 * <p>{@link #PROPER_CASE}, {@link #UPPERCASE} and {@link #LOWERCASE} change letters only and leave everything
 * else where it is. The others split the text into <em>words</em> and join them in a new style. Words are runs
 * of letters and digits, split further where the capitalisation changes ({@code addExp} and {@code XMLParser}
 * become {@code add, Exp} and {@code XML, Parser}); anything else separates words. Text that consists only of
 * punctuation, such as the terminal {@code '+'}, has no words, so each punctuation run is turned into a word
 * naming it ({@code Plus}) exactly as in generated identifiers.
 *
 * <pre>
 *                  "Add Exp"   "XMLParser"  "--"
 * ProperCase       Add Exp     Xmlparser    --
 * Uppercase        ADD EXP     XMLPARSER    --
 * Lowercase        add exp     xmlparser    --
 * PascalCase       AddExp      XmlParser    Minusminus
 * CamelCase        addExp      xmlParser    minusminus
 * KebabCase        add-exp     xml-parser   minusminus
 * KebabUpperCase   ADD-EXP     XML-PARSER   MINUSMINUS
 * SnakeCase        add_exp     xml_parser   minusminus
 * SnakeUpperCase   ADD_EXP     XML_PARSER   MINUSMINUS
 * </pre>
 */
public enum CaseStyle {
    PROPER_CASE("ProperCase", CaseStyle::properCase),
    UPPERCASE("Uppercase", text -> text.toUpperCase(Locale.ROOT)),
    LOWERCASE("Lowercase", text -> text.toLowerCase(Locale.ROOT)),
    PASCAL_CASE("PascalCase", text -> joinWords(text, true, "")),
    CAMEL_CASE("CamelCase", text -> joinWords(text, false, "")),
    KEBAB_CASE("KebabCase", text -> joinLower(text, "-").toLowerCase(Locale.ROOT)),
    KEBAB_UPPER_CASE("KebabUpperCase", text -> joinLower(text, "-").toUpperCase(Locale.ROOT)),
    SNAKE_CASE("SnakeCase", text -> joinLower(text, "_").toLowerCase(Locale.ROOT)),
    SNAKE_UPPER_CASE("SnakeUpperCase", text -> joinLower(text, "_").toUpperCase(Locale.ROOT));

    private final String filterName;
    private final UnaryOperator<String> conversion;

    CaseStyle(String filterName, UnaryOperator<String> conversion) {
        this.filterName = filterName;
        this.conversion = conversion;
    }

    /** The name of the Pebble filter, for example {@code PascalCase}. */
    public String filterName() {
        return filterName;
    }

    public String apply(String text) {
        return conversion.apply(text);
    }

    // ---- conversions -------------------------------------------------------------------------------

    /** Capitalises the first letter of every run of letters and digits and lower-cases the rest of it. */
    private static String properCase(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        boolean inWord = false;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isLetterOrDigit(cp)) {
                sb.appendCodePoint(inWord ? Character.toLowerCase(cp) : Character.toTitleCase(cp));
                inWord = true;
            } else {
                sb.appendCodePoint(cp);
                inWord = false;
            }
        }
        return sb.toString();
    }

    /** PascalCase ({@code capitaliseFirst}) or camelCase of the words of {@code text}. */
    private static String joinWords(String text, boolean capitaliseFirst, String separator) {
        List<String> words = words(text);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.size(); i++) {
            if (i > 0) {
                sb.append(separator);
            }
            String word = words.get(i).toLowerCase(Locale.ROOT);
            sb.append(i == 0 && !capitaliseFirst ? word : capitalise(word));
        }
        return sb.toString();
    }

    private static String joinLower(String text, String separator) {
        return String.join(separator, words(text));
    }

    private static String capitalise(String word) {
        if (word.isEmpty()) {
            return word;
        }
        int first = word.codePointAt(0);
        return new StringBuilder().appendCodePoint(Character.toTitleCase(first))
                .append(word, Character.charCount(first), word.length()).toString();
    }

    // ---- words -------------------------------------------------------------------------------------

    /** The words of {@code text} as described on {@link CaseStyle}; capitalisation of each word is as found. */
    static List<String> words(String text) {
        boolean hasLetterOrDigit = text.codePoints().anyMatch(Character::isLetterOrDigit);
        return hasLetterOrDigit ? wordsOfLettersAndDigits(text) : namesOfPunctuation(text);
    }

    private static List<String> wordsOfLettersAndDigits(String text) {
        List<String> words = new ArrayList<>();
        StringBuilder chunk = new StringBuilder();
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isLetterOrDigit(cp)) {
                chunk.appendCodePoint(cp);
            } else {
                splitAtCapitalisation(chunk.toString(), words);
                chunk.setLength(0);
            }
        }
        splitAtCapitalisation(chunk.toString(), words);
        return words;
    }

    /** Splits {@code addExp} before the capital, and {@code XMLParser} before the last capital of the acronym. */
    private static void splitAtCapitalisation(String chunk, List<String> words) {
        if (chunk.isEmpty()) {
            return;
        }
        int[] cps = chunk.codePoints().toArray();
        int start = 0;
        for (int i = 1; i < cps.length; i++) {
            boolean lowerThenUpper = (Character.isLowerCase(cps[i - 1]) || Character.isDigit(cps[i - 1]))
                    && Character.isUpperCase(cps[i]);
            boolean acronymEnds = Character.isUpperCase(cps[i - 1]) && Character.isUpperCase(cps[i])
                    && i + 1 < cps.length && Character.isLowerCase(cps[i + 1]);
            if (lowerThenUpper || acronymEnds) {
                words.add(new String(cps, start, i - start));
                start = i;
            }
        }
        words.add(new String(cps, start, cps.length - start));
    }

    /** For text with no letters or digits: each run of punctuation becomes one word made of the characters' names. */
    private static List<String> namesOfPunctuation(String text) {
        List<String> words = new ArrayList<>();
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isWhitespace(cp) || cp == '_') {
                if (run.length() > 0) {
                    words.add(run.toString());
                    run.setLength(0);
                }
            } else {
                run.append(SpecialCharacterNames.of(cp));
            }
        }
        if (run.length() > 0) {
            words.add(run.toString());
        }
        return words;
    }
}
