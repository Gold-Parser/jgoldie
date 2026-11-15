package com.semitwist.goldie.grmc;

import com.semitwist.goldie.token.Token;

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

    public boolean isError() {
        return severity == Severity.ERROR;
    }

    @Override
    public String toString() {
        return "%s(%d:%d): %s: %s".formatted(
                location.file(), location.line(), location.column(), severity.label(), message);
    }
}
