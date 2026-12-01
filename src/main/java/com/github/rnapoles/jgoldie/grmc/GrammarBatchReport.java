package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.grmc.GrammarOutcome.Status;
import java.nio.file.Path;
import java.util.List;

/** Renders the outcomes of a {@link GrammarBatch} as a plain-text report: a summary, one line per grammar, then the problems. */
public final class GrammarBatchReport {
    private static final String NEWLINE = System.lineSeparator();

    private GrammarBatchReport() {}

    /** @param directory the folder the grammars came from; file names in the report are relative to it */
    public static String render(Path directory, List<GrammarOutcome> outcomes) {
        StringBuilder text = new StringBuilder();
        text.append("Grammar compilation report").append(NEWLINE);
        text.append("Directory: ").append(directory).append(NEWLINE);
        text.append("Grammars: ").append(outcomes.size())
                .append("  OK: ").append(count(outcomes, Status.OK))
                .append("  Failed: ").append(count(outcomes, Status.FAILED))
                .append("  Crashed: ").append(count(outcomes, Status.CRASHED)).append(NEWLINE).append(NEWLINE);
        outcomes.forEach(o -> text.append(summaryLine(directory, o)).append(NEWLINE));
        outcomes.stream().filter(o -> !o.succeeded()).forEach(o -> text.append(NEWLINE).append(details(directory, o)));
        return text.toString();
    }

    private static long count(List<GrammarOutcome> outcomes, Status status) {
        return outcomes.stream().filter(o -> o.status() == status).count();
    }

    private static String summaryLine(Path directory, GrammarOutcome o) {
        return "%-8s %s  (%d Error(s), %d Warning(s), %d ms)".formatted(
                o.status(), name(directory, o), o.errors(), o.warnings(), o.millis());
    }

    private static String details(Path directory, GrammarOutcome o) {
        StringBuilder text = new StringBuilder("== ").append(name(directory, o)).append(" (").append(o.status()).append(')')
                .append(NEWLINE);
        o.messages().forEach(message -> text.append(message).append(NEWLINE));
        return text.toString();
    }

    private static Path name(Path directory, GrammarOutcome o) {
        return o.grammar().startsWith(directory) ? directory.relativize(o.grammar()) : o.grammar();
    }
}
