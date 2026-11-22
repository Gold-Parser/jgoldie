package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DiagnosticsProviderTest {

    private final DiagnosticsProvider provider = new DiagnosticsProvider();

    @Test
    void validGrammarHasNoDiagnostics() {
        assertTrue(provider.diagnose(LspFixtures.SAMPLE, "t.grm").isEmpty());
    }

    @Test
    void undefinedNonterminalIsAnErrorOnItsLine() {
        List<Map<String, Object>> d = provider.diagnose(LspFixtures.SAMPLE.replace("<Term>\n", "<Nope>\n"), "t.grm");
        assertEquals(1, d.size());
        assertEquals(1, d.get(0).get("severity"));
        assertEquals("goldie", d.get(0).get("source"));
        assertTrue(((String) d.get(0).get("message")).contains("Nope"), d.get(0).toString());
    }

    @Test
    void syntaxErrorIsReportedWithAZeroBasedRange() {
        List<Map<String, Object>> d = provider.diagnose("<A> ::= x\n??? \n", "t.grm");
        assertTrue(!d.isEmpty());
        assertEquals(1, Json.get(d.get(0), "range", "start", "line"));
    }

    @Test
    void emptyRangeAtEndOfInputIsWidenedSoItShowsASquiggle() {
        List<Map<String, Object>> d = provider.diagnose("<A> ::=", "t.grm");
        assertTrue(!d.isEmpty());
        Object start = Json.get(d.get(0), "range", "start", "character");
        Object end = Json.get(d.get(0), "range", "end", "character");
        assertTrue(((Number) end).intValue() > ((Number) start).intValue(), d.get(0).toString());
    }

    @Test
    void warningsHaveWarningSeverity() {
        List<Map<String, Object>> d = provider.diagnose("\"Bogus Param\" = x\n<A> ::= y\ny = 'y'\n", "t.grm");
        assertTrue(d.stream().anyMatch(m -> Integer.valueOf(2).equals(m.get("severity"))), d.toString());
    }
}
