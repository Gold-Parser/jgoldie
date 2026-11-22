package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.token.Token;
import java.util.List;

/** A warning or error found while compiling a grammar, located at a token of the grammar source. */
public record Diagnostic(Severity severity, Token location, String message) {

    public enum Severity {
        WARNING("Warning"), ERROR("Error");

        private final String label;

        Severity(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** This problem as a {@link com.github.rnapoles.jgoldie.diagnostic.Diagnostic}, which knows its whole span and renders as text, JSON or source excerpt. */
    public com.github.rnapoles.jgoldie.diagnostic.Diagnostic toReport() {
        return new com.github.rnapoles.jgoldie.diagnostic.Diagnostic(
                isError() ? com.github.rnapoles.jgoldie.diagnostic.Diagnostic.Severity.ERROR
                        : com.github.rnapoles.jgoldie.diagnostic.Diagnostic.Severity.WARNING,
                com.github.rnapoles.jgoldie.diagnostic.Diagnostic.Kind.GRAMMAR, message, location.span(),
                "", List.of(), null);
    }

    public boolean isError() {
        return severity == Severity.ERROR;
    }

    @Override
    public String toString() {
        return "%s(%d:%d): %s: %s".formatted(
                location.file(), location.line(), location.column(), severity.label(), message);
    }
}
