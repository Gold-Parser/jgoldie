package com.semitwist.goldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Confirms {@link IdCase#parse} against GOLD Parser Builder's own {@code GetTypeCase} (read from the
 * project's decompiled reference, {@code ProgramTemplate.cs}): the same recognised spellings, and the same
 * silent fallback for anything else.
 */
class IdCaseTest {

    @Test
    void recognisesTheAuthoritativeSpellingsCaseInsensitively() {
        assertEquals(IdCase.UPPER, IdCase.parse("UPPERCASE"));
        assertEquals(IdCase.UPPER, IdCase.parse("uppercase"));
        assertEquals(IdCase.LOWER, IdCase.parse("LOWERCASE"));
        assertEquals(IdCase.PROPER, IdCase.parse("PROPERCASE"));
        assertEquals(IdCase.PROPER, IdCase.parse("PASCALCASE"));
        assertEquals(IdCase.PROPER, IdCase.parse("PascalCase"));
    }

    @Test
    void thisProjectsOwnShortFormsAreAcceptedToo() {
        assertEquals(IdCase.UPPER, IdCase.parse("Upper"));
        assertEquals(IdCase.PROPER, IdCase.parse("Proper"));
        assertEquals(IdCase.LOWER, IdCase.parse("Lower"));
        assertEquals(IdCase.NONE, IdCase.parse("None"));
    }

    @Test
    void anythingUnrecognisedSilentlyBecomesNoneNeverAnError() {
        // GetTypeCase has no error path at all: any value it doesn't recognise, including "Camelcase" (not
        // yet distinguished from AsIs here — see the class documentation), falls back to AsIs.
        assertEquals(IdCase.NONE, IdCase.parse(""));
        assertEquals(IdCase.NONE, IdCase.parse("Shouting"));
        assertEquals(IdCase.NONE, IdCase.parse("Camelcase"));
        assertEquals(IdCase.NONE, IdCase.parse("   "));
    }

    @Test
    void properLowersEveryLetterOfAWordButTheFirst() {
        assertEquals("Add", IdCase.PROPER.apply("add"));
        assertEquals("Add", IdCase.PROPER.apply("ADD"));
    }

    @Test
    void noneLeavesTheWordExactlyAsGiven() {
        assertEquals("AdD", IdCase.NONE.apply("AdD"));
    }

    @Test
    void emptyWordsStayEmptyInEveryCase() {
        for (IdCase style : IdCase.values()) {
            assertEquals("", style.apply(""));
        }
    }
}
