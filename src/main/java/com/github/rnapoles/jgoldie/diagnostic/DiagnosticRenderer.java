package com.github.rnapoles.jgoldie.diagnostic;

import java.util.List;

/** Turns diagnostics into text (Strategy). */
public interface DiagnosticRenderer {

    /** One diagnostic. */
    String render(Diagnostic diagnostic);

    /** A whole report; the default is the diagnostics one after the other, each ending with a line break. */
    default String render(List<Diagnostic> diagnostics) {
        StringBuilder sb = new StringBuilder();
        for (Diagnostic diagnostic : diagnostics) {
            sb.append(render(diagnostic));
            if (sb.charAt(sb.length() - 1) != '\n') {
                sb.append('\n');
            }
        }
        return sb.toString();
    }
}
