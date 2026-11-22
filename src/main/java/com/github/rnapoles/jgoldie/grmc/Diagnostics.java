package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/** Collects the warnings and errors reported while compiling one grammar. */
public final class Diagnostics {
    private final List<Diagnostic> all = new ArrayList<>();
    private int errorCount;
    private int warningCount;

    public void error(Token location, String message) {
        add(new Diagnostic(Diagnostic.Severity.ERROR, location, message));
    }

    public void warning(Token location, String message) {
        add(new Diagnostic(Diagnostic.Severity.WARNING, location, message));
    }

    private void add(Diagnostic diagnostic) {
        all.add(diagnostic);
        if (diagnostic.isError()) {
            errorCount++;
        } else {
            warningCount++;
        }
    }

    public List<Diagnostic> all() {
        return List.copyOf(all);
    }

    /** All problems as structured diagnostics, in the order they were found. */
    public List<com.github.rnapoles.jgoldie.diagnostic.Diagnostic> reports() {
        return all.stream().map(Diagnostic::toReport).toList();
    }

    public int errorCount() {
        return errorCount;
    }

    public int warningCount() {
        return warningCount;
    }

    public boolean hasErrors() {
        return errorCount > 0;
    }

    /** Every message, one per entry, followed by an "N Error(s), M Warning(s)" line. */
    public String summary() {
        StringJoiner joiner = new StringJoiner("\n");
        all.forEach(d -> joiner.add(d.toString()));
        joiner.add("%d Error(s), %d Warning(s)".formatted(errorCount, warningCount));
        return joiner.toString();
    }
}
