package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConflictDiagnosticsTest {

    private static final String SUM = "\"Start Symbol\" = <E>\nNumber = {Digit}+\n\n<E> ::= <E> '+' <E>\n      | Number\n";

    private static List<Map<String, Object>> conflicts(List<Map<String, Object>> all) {
        return all.stream().filter(d -> "conflict".equals(d.get("code"))).toList();
    }

    @Test
    void aConflictIsOneWarningOnTheRuleWithTheShortestInput() {
        List<Map<String, Object>> found = conflicts(new DiagnosticsProvider().diagnose(SUM, "t.grm"));
        assertEquals(1, found.size());
        Map<String, Object> d = found.get(0);
        assertEquals(2, d.get("severity"));
        assertEquals(3, Json.get(d, "range", "start", "line"));
        String message = (String) d.get("message");
        assertTrue(message.contains("after:   Number + Number"), message);
        assertTrue(message.contains("shift:"), message);
        assertTrue(message.contains("reduce:"), message);
    }

    @Test
    void theCompilersOwnConflictWarningIsNotShownTwice() {
        List<Map<String, Object>> all = new DiagnosticsProvider().diagnose(SUM, "t.grm");
        assertTrue(all.stream().noneMatch(d -> ((String) d.get("message")).startsWith("Shift-Reduce conflict")),
                all.toString());
    }

    @Test
    void withTheCheckOffTheCompilersWarningStays() {
        var options = DiagnosticsProvider.LintOptions.defaults().checks();
        var without = new java.util.HashSet<>(options);
        without.remove(com.github.rnapoles.jgoldie.lint.GrammarLinter.Check.CONFLICT);
        List<Map<String, Object>> all = new DiagnosticsProvider(new DiagnosticsProvider.LintOptions(without))
                .diagnose(SUM, "t.grm");
        assertTrue(conflicts(all).isEmpty());
        assertTrue(all.stream().anyMatch(d -> ((String) d.get("message")).startsWith("Shift-Reduce conflict")),
                all.toString());
    }
}
