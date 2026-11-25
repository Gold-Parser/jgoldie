package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LintDiagnosticsTest {

    private static final String UNUSED = "\"Start Symbol\" = <A>\nX = 'x'\n<A> ::= X\nY = 'y'\n";
    private static final String UNREACHABLE = "\"Start Symbol\" = <A>\nX = 'x'\n<A> ::= X\n<Z> ::= X\n";

    private static Map<String, Object> withCode(List<Map<String, Object>> list, String code) {
        return list.stream().filter(d -> code.equals(d.get("code"))).findFirst().orElse(null);
    }

    @Test
    void unusedTerminalIsAWarningOnItsDefinition() {
        Map<String, Object> d = withCode(new DiagnosticsProvider().diagnose(UNUSED, "t.grm"), "unused-terminal");
        assertEquals(2, d.get("severity"));
        assertEquals(3, Json.get(d, "range", "start", "line"));
        assertEquals("Y", Json.string(d, "data", "symbol"));
    }

    @Test
    void unusedTerminalIsTaggedUnnecessarySoEditorsFadeIt() {
        Map<String, Object> d = withCode(new DiagnosticsProvider().diagnose(UNUSED, "t.grm"), "unused-terminal");
        assertEquals(List.of(1), d.get("tags"));
    }

    @Test
    void unreachableNonterminalIsReported() {
        Map<String, Object> d = withCode(new DiagnosticsProvider().diagnose(UNREACHABLE, "t.grm"), "unreachable-nonterminal");
        assertEquals("<Z>", Json.string(d, "data", "symbol"));
    }

    @Test
    void lintIsNotRunWhenTheGrammarDoesNotCompile() {
        List<Map<String, Object>> d = new DiagnosticsProvider().diagnose(UNUSED + "<B> ::= <Missing>\n", "t.grm");
        assertTrue(d.stream().noneMatch(x -> "unused-terminal".equals(x.get("code"))), d.toString());
    }

    @Test
    void directLeftRecursionIsNotReportedByDefault() {
        assertTrue(new DiagnosticsProvider().diagnose(LspFixtures.SAMPLE, "t.grm").isEmpty());
    }

    @Test
    void leftRecursionCanBeSwitchedOn() {
        DiagnosticsProvider provider = new DiagnosticsProvider(DiagnosticsProvider.LintOptions.all());
        assertTrue(withCode(provider.diagnose(LspFixtures.SAMPLE, "t.grm"), "left-recursion") != null);
    }

    @Test
    void lintCanBeSwitchedOff() {
        DiagnosticsProvider provider = new DiagnosticsProvider(DiagnosticsProvider.LintOptions.none());
        assertTrue(provider.diagnose(UNUSED, "t.grm").isEmpty());
    }
}
