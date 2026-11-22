package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Compiles a grammar and turns what the compiler reports (syntax errors, undefined symbols, warnings) into LSP
 * diagnostics. Goldie's diagnostics already carry UTF-16 offsets, which are what LSP positions count.
 */
public final class DiagnosticsProvider {
    private static final int ERROR = 1;
    private static final int WARNING = 2;

    public List<Map<String, Object>> diagnose(String text, String name) {
        Positions positions = new Positions(text);
        List<Diagnostic> reports;
        try {
            CompilationResult result = new GrammarCompiler().compile(text, name);
            reports = result.diagnostics().reports();
        } catch (GrammarCompileException e) {
            reports = e.reports();
        } catch (GoldieException | IllegalStateException | StackOverflowError e) {
            return List.of(diagnostic(positions, text, 0, 0, ERROR, "internal", String.valueOf(e.getMessage())));
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Diagnostic d : reports) {
            result.add(diagnostic(positions, text, d.span().offset(), d.span().endOffset(),
                    d.isError() ? ERROR : WARNING, d.kind().code(), d.message()));
        }
        return result;
    }

    private static Map<String, Object> diagnostic(Positions positions, String text, int start, int end, int severity,
                                                  String code, String message) {
        int from = start;
        int to = end;
        if (to <= from) { // an empty range would show no squiggle: widen it to the neighbouring character
            if (from < text.length()) {
                to = from + 1;
            } else if (from > 0) {
                from = from - 1;
                to = start;
            }
        }
        return Json.obj("range", positions.range(from, to), "severity", severity, "code", code,
                "source", "goldie", "message", message);
    }
}
