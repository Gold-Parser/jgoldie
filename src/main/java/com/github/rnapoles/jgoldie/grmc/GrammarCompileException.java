package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import java.util.List;

/**
 * The grammar could not be compiled. {@link #diagnostics()} lists the problems the compiler found in a grammar that
 * was well-formed; {@link #reports()} lists every problem, syntax errors included, as structured diagnostics.
 */
public class GrammarCompileException extends GoldieException {
    private static final long serialVersionUID = 1L;

    private final transient List<Diagnostic> diagnostics;
    private final transient List<com.github.rnapoles.jgoldie.diagnostic.Diagnostic> reports;

    public GrammarCompileException(String message, List<Diagnostic> diagnostics) {
        super(message);
        this.diagnostics = List.copyOf(diagnostics);
        this.reports = this.diagnostics.stream().map(Diagnostic::toReport).toList();
    }

    /** For a grammar with syntax errors, of which there can be several. */
    public GrammarCompileException(String message, List<com.github.rnapoles.jgoldie.diagnostic.Diagnostic> reports, boolean syntax) {
        super(message);
        this.diagnostics = List.of();
        this.reports = List.copyOf(reports);
    }

    /** Every problem found, sorted by position where they have one, each with its span and (for syntax errors) the expected tokens. */
    public List<com.github.rnapoles.jgoldie.diagnostic.Diagnostic> reports() {
        return reports;
    }

    public List<Diagnostic> diagnostics() {
        return diagnostics;
    }
}
