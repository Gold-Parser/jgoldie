package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.cgt.CgtWriter;
import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.grmc.GrammarOutcome.Status;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Compiles several grammar files one after the other. A grammar that fails, even with an unexpected exception,
 * never stops the batch: each file gets a {@link GrammarOutcome}. Optionally, every grammar that compiles is saved
 * as a {@code .cgt} file.
 */
public final class GrammarBatch {
    private final CompilerOptions options;
    private final GrammarCompiler compiler;
    private final Function<Path, Path> cgtFileFor;

    /** Compiles without saving the results. */
    public GrammarBatch(CompilerOptions options) {
        this(options, null);
    }

    /** @param cgtFileFor where to save the compiled form of a grammar file; null to save nothing */
    public GrammarBatch(CompilerOptions options, Function<Path, Path> cgtFileFor) {
        this.options = Objects.requireNonNull(options, "options");
        this.compiler = new GrammarCompiler(options);
        this.cgtFileFor = cgtFileFor;
    }

    public List<GrammarOutcome> compileAll(List<Path> grammars) {
        return grammars.stream().map(this::compile).toList();
    }

    public GrammarOutcome compile(Path grammar) {
        long start = System.nanoTime();
        try {
            CompilationResult result = compiler.compileFile(grammar);
            save(grammar, result);
            return outcome(grammar, Status.OK, result.diagnostics().reports(), start);
        } catch (GrammarCompileException e) {
            return outcome(grammar, Status.FAILED, e.reports(), start);
        } catch (GoldieException e) {
            return failure(grammar, Status.FAILED, e.getMessage(), start);
        } catch (RuntimeException e) {
            return failure(grammar, Status.CRASHED, e.getClass().getSimpleName() + ": " + e.getMessage(), start);
        }
    }

    private void save(Path grammar, CompilationResult result) {
        if (cgtFileFor == null) {
            return;
        }
        Path file = cgtFileFor.apply(grammar);
        if (options.progress() != null) {
            options.progress().accept("Saving CGT to '%s'".formatted(file));
        }
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
        } catch (IOException e) {
            throw new GoldieException("Cannot create folder for '%s': %s".formatted(file, e.getMessage()), e);
        }
        CgtWriter.save(result.language(), file);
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
