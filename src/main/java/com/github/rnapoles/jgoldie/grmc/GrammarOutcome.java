package com.github.rnapoles.jgoldie.grmc;

import java.nio.file.Path;
import java.util.List;

/**
 * What happened when one grammar file was compiled as part of a batch.
 *
 * @param grammar  the grammar file
 * @param status   how the compilation ended
 * @param errors   number of errors found (an unexpected failure counts as one)
 * @param warnings number of warnings found
 * @param millis   how long the compilation took
 * @param messages one line per problem, or the reason for an unexpected failure
 */
public record GrammarOutcome(Path grammar, Status status, int errors, int warnings, long millis, List<String> messages) {

    public enum Status {
        /** Compiled; there may be warnings. */
        OK,
        /** The grammar has errors, or could not be read. */
        FAILED,
        /** The compiler itself failed with an unexpected exception. */
        CRASHED
    }

    public GrammarOutcome {
        messages = List.copyOf(messages);
    }

    public boolean succeeded() {
        return status == Status.OK;
    }
}
