package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.grmc.GrammarOutcome.Status;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Compiles several grammar files one after the other. A grammar that fails, even with an unexpected exception,
 * never stops the batch: each file gets a {@link GrammarOutcome}.
 */
public final class GrammarBatch {
    private final GrammarCompiler compiler;

    public GrammarBatch(CompilerOptions options) {
        this.compiler = new GrammarCompiler(Objects.requireNonNull(options, "options"));
    }

    public List<GrammarOutcome> compileAll(List<Path> grammars) {
        return grammars.stream().map(this::compile).toList();
    }

    public GrammarOutcome compile(Path grammar) {
        long start = System.nanoTime();
        try {
            CompilationResult result = compiler.compileFile(grammar);
            return outcome(grammar, Status.OK, result.diagnostics().reports(), start);
        } catch (GrammarCompileException e) {
            return outcome(grammar, Status.FAILED, e.reports(), start);
        } catch (GoldieException e) {
            return failure(grammar, Status.FAILED, e.getMessage(), start);
        } catch (RuntimeException e) {
            return failure(grammar, Status.CRASHED, e.getClass().getSimpleName() + ": " + e.getMessage(), start);
        }
    }

    private static GrammarOutcome outcome(Path grammar, Status status, List<Diagnostic> reports, long start) {
        int errors = (int) reports.stream().filter(Diagnostic::isError).count();
        List<String> messages = reports.stream().map(Diagnostic::toString).toList();
        return new GrammarOutcome(grammar, status, errors, reports.size() - errors, millisSince(start), messages);
    }

    private static GrammarOutcome failure(Path grammar, Status status, String message, long start) {
        return new GrammarOutcome(grammar, status, 1, 0, millisSince(start), List.of(message));
    }

    private static long millisSince(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
