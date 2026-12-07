package com.github.rnapoles.jgoldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.rnapoles.jgoldie.template.pgt.IdCase;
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
        // GetTypeCase has no error path at all: any value it doesn't recognise, falls back to AsIs.
        assertEquals(IdCase.NONE, IdCase.parse(""));
        assertEquals(IdCase.NONE, IdCase.parse("Shouting"));
        assertEquals(IdCase.CAMEL, IdCase.parse("Camelcase"));
        assertEquals(IdCase.NONE, IdCase.parse("   "));
    }

    @Test
    void properLowersEveryLetterOfAWordButTheFirst() {
        assertEquals("Add", IdCase.PROPER.apply("add"));
        assertEquals("Add", IdCase.PROPER.apply("ADD"));
    }

    @Test
    void camelLowersTheFirstWordOnly() {
        assertEquals("add", IdCase.CAMEL.apply("ADD", true));
        assertEquals("Exp", IdCase.CAMEL.apply("eXP", false));
        assertEquals("Exp", IdCase.CAMEL.apply("eXP"));
        assertEquals("Add", IdCase.PROPER.apply("AdD", true), "other cases ignore the position");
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
