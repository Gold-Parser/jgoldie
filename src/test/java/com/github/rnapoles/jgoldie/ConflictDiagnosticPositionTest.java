package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.diagnostic.RichDiagnosticRenderer;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Conflict warnings point at the grammar rule involved, so text, rich and JSON/LSP positions are right. */
class ConflictDiagnosticPositionTest {

    private static final String GRAMMAR = String.join("\n",
            "\"Start Symbol\" = <S>",
            "Id = {Letter}+",
            "{WS} = {Whitespace}",
            "Whitespace = {WS}+",
            "",
            "<S> ::= <Stmt>",
            "<Stmt> ::= 'if' Id 'then' <Stmt>",
            "         | 'if' Id 'then' <Stmt> 'else' <Stmt>",
            "         | Id",
            "");

    private static List<Diagnostic> reports() {
        return new GrammarCompiler().compile(GRAMMAR, "d.grm").diagnostics().reports();
    }

    @Test
    void shiftReduceConflictIsReportedAtTheReducedRule() {
        Diagnostic d = reports().stream().filter(x -> x.message().startsWith("Shift-Reduce")).findFirst().orElseThrow();
        assertEquals(7, d.span().line());
        assertEquals(12, d.span().column());
    }

    @Test
    void textDiagnosticShowsTheRuleLine() {
        String text = new GrammarCompiler().compile(GRAMMAR, "d.grm").diagnostics().all().stream()
                .filter(x -> x.message().startsWith("Shift-Reduce")).findFirst().orElseThrow().toString();
        assertTrue(text.startsWith("d.grm(7:12): Warning: Shift-Reduce"), text);
    }

    @Test
    void richDiagnosticHasPositionSnippetAndCaret() {
        String rich = new RichDiagnosticRenderer(GRAMMAR).render(reports());
        assertTrue(rich.contains(" --> d.grm:7:12\n"), rich);
        assertTrue(rich.contains("7 | <Stmt> ::= 'if' Id 'then' <Stmt>\n"), rich);
        assertTrue(rich.contains("  |            ^^^^^"), rich);
        assertTrue(rich.contains("= note: In LALR State"), rich);
    }
}
