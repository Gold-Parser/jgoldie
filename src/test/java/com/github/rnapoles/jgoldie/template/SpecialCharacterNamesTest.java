package com.github.rnapoles.jgoldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;

import com.github.rnapoles.jgoldie.template.pgt.SpecialCharacterNames;
import org.junit.jupiter.api.Test;

/**
 * Confirms {@link SpecialCharacterNames} against GOLD Parser Builder's own {@code BuilderUtility.CharNameShort}
 * (read from the project's decompiled reference), character by character.
 */
class SpecialCharacterNamesTest {

    /** Every entry of {@code CharNameShort}'s switch, exactly as spelled there. */
    private static final Map<Character, String> AUTHORITATIVE = Map.ofEntries(
            Map.entry(' ', "Space"), Map.entry('!', "Exclam"), Map.entry('"', "Quote"), Map.entry('#', "Num"),
            Map.entry('$', "Dollar"), Map.entry('%', "Percent"), Map.entry('&', "Amp"), Map.entry('\'', "Apost"),
            Map.entry('(', "LParen"), Map.entry(')', "RParen"), Map.entry('*', "Times"), Map.entry('+', "Plus"),
            Map.entry(',', "Comma"), Map.entry('-', "Minus"), Map.entry('.', "Dot"), Map.entry('/', "Div"),
            Map.entry(':', "Colon"), Map.entry(';', "Semi"), Map.entry('<', "Lt"), Map.entry('=', "Eq"),
            Map.entry('>', "Gt"), Map.entry('?', "Question"), Map.entry('@', "At"), Map.entry('[', "LBracket"),
            Map.entry('\\', "Backslash"), Map.entry(']', "RBracket"), Map.entry('^', "Caret"),
            Map.entry('_', "UScore"), Map.entry('`', "Accent"), Map.entry('{', "LBrace"), Map.entry('|', "Pipe"),
            Map.entry('}', "RBrace"), Map.entry('~', "Tilde"));

    @Test
    void everyAsciiPunctuationCharacterMatchesTheAuthoritativeSpelling() {
        AUTHORITATIVE.forEach((character, name) -> assertEquals(name, SpecialCharacterNames.of(character), "'" + character + "'"));
    }

    @Test
    void previousGuessesForSomeOfTheseWereWrongAndAreNowCorrected() {
        // This project used to spell these differently before the authoritative source was available.
        assertEquals("Apost", SpecialCharacterNames.of('\''));
        assertEquals("LParen", SpecialCharacterNames.of('('));
        assertEquals("RParen", SpecialCharacterNames.of(')'));
        assertEquals("LBracket", SpecialCharacterNames.of('['));
        assertEquals("RBracket", SpecialCharacterNames.of(']'));
        assertEquals("LBrace", SpecialCharacterNames.of('{'));
        assertEquals("RBrace", SpecialCharacterNames.of('}'));
        assertEquals("Accent", SpecialCharacterNames.of('`'));
    }

    @Test
    void anythingOutsideThatTableIsPassedThroughLiterallyNotGivenASyntheticName() {
        // CharNameShort's default case returns the character itself; this project used to invent a "Uxxxx"
        // name instead, which this test and the table above both confirm is no longer the case.
        assertEquals("\u20AC", SpecialCharacterNames.of(0x20AC));
        assertEquals("\u00E9", SpecialCharacterNames.of(0x00E9));
        assertEquals(new String(Character.toChars(0x1F600)), SpecialCharacterNames.of(0x1F600));
    }

    @Test
    void lettersAndDigitsAreNeverLookedUpInPracticeButWouldPassThroughToo() {
        assertEquals("a", SpecialCharacterNames.of('a'));
        assertEquals("5", SpecialCharacterNames.of('5'));
    }
}
