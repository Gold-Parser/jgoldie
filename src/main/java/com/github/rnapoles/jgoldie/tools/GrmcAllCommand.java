package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.grmc.CompilerOptions;
import com.github.rnapoles.jgoldie.grmc.GrammarBatch;
import com.github.rnapoles.jgoldie.grmc.GrammarBatchReport;
import com.github.rnapoles.jgoldie.grmc.GrammarOutcome;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;

/** Compiles every {@code .grm} file in a folder and writes a report of the results. */
public final class GrmcAllCommand implements Command {
    static final String DEFAULT_DIRECTORY = "test-grammars";
    static final String DEFAULT_REPORT = "grmc-report.txt";
    private static final String GRAMMAR_EXTENSION = ".grm";

    private static final String HELP = """
            Compiles every .grm grammar in a folder (and its subfolders) and writes a report of the results.
            Each grammar that compiles is saved as a .cgt file; a grammar that fails does not stop the others.

            Usage:   jgoldie grmc-all [options]
            Example: jgoldie grmc-all
                     jgoldie grmc-all -d my-grammars -o results.txt --gold

            Options:
              --help, /?            Displays this help screen
              -d, --dir <folder>    Folder with the grammars (default: '%s')
              -o, --out <filename>  Report file (default: '%s')
              -c, --cgt-dir <folder>
                                    Folder for the .cgt files, keeping the grammars' subfolders
                                    (default: next to each grammar)
              -v, --verbose         Verbose, displays progress and timings for each step of each grammar
              --gold                Imitate GOLD's output as closely as possible
              --minimize            Merge lexer DFA states that cannot be told apart

            The exit code is 1 if any grammar failed to compile.
            """.formatted(DEFAULT_DIRECTORY, DEFAULT_REPORT);

    @Override public String name() { return "grmc-all"; }
    @Override public String summary() { return "Compile all .grm grammars in a folder and write a report"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        Options options;
        try {
            options = new Options().flag("help", null).value("dir", "-d").value("out", "-o").value("cgt-dir", "-c")
                    .flag("verbose", "-v").flag("gold", null).flag("minimize", null).parse(args);
        } catch (Options.UsageException e) {
            return ToolSupport.usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            printHelp(out);
            return 0;
        }
        if (!options.positionals().isEmpty()) {
            return ToolSupport.usageError(err, "Unexpected argument: " + options.positionals().get(0));
        }
        Path directory = Path.of(options.get("dir", DEFAULT_DIRECTORY));
        if (!Files.isDirectory(directory)) {
            err.println("Not a folder: " + directory);
            return 1;
        }
        Path reportFile = Path.of(options.get("out", DEFAULT_REPORT));
        CompilerOptions compilerOptions = CompilerOptions.defaults()
                .withGoldCompatibility(options.isSet("gold"))
                .withMinimizedDfa(options.isSet("minimize"))
                .withProgress(options.isSet("verbose") ? out::println : null);
        try {
            Function<Path, Path> cgtFileFor = cgtLocator(directory, options);
            return compileAndReport(directory, reportFile, new GrammarBatch(compilerOptions, cgtFileFor),
                    options.isSet("verbose"), out);
        } catch (IOException | UncheckedIOException e) {
            err.println("Cannot write '%s': %s".formatted(reportFile, e.getMessage()));
            return 1;
        }
    }

    /** Next to the grammar, or under {@code --cgt-dir} at the grammar's position relative to the grammar folder. */
    private static Function<Path, Path> cgtLocator(Path directory, Options options) {
        if (!options.isSet("cgt-dir")) {
            return grammar -> grammar.resolveSibling(ToolSupport.defaultOutputName(grammar, "cgt"));
        }
        Path cgtDirectory = Path.of(options.get("cgt-dir", ""));
        return grammar -> {
            Path relative = directory.relativize(grammar);
            return cgtDirectory.resolve(relative).resolveSibling(ToolSupport.defaultOutputName(grammar, "cgt"));
        };
    }

    private static int compileAndReport(Path directory, Path reportFile, GrammarBatch batch, boolean verbose,
                                        PrintStream out) throws IOException {
        List<Path> grammars = WatchSupport.testCases(directory, GRAMMAR_EXTENSION);
        List<GrammarOutcome> outcomes = grammars.stream().map(grammar -> {
            if (verbose) {
                out.println("== " + grammar);
            }
            return batch.compile(grammar);
        }).toList();
        Files.writeString(reportFile, GrammarBatchReport.render(directory, outcomes), StandardCharsets.UTF_8);
        long failed = outcomes.stream().filter(o -> !o.succeeded()).count();
        out.printf("Compiled %d grammar(s), %d failed. Report saved to '%s'%n", outcomes.size(), failed, reportFile);
        return failed == 0 ? 0 : 1;
    }

    private static void printHelp(PrintStream out) {
        out.println(GoldieInfo.header("GRMC-ALL: Compile a folder of grammars"));
        out.println();
        out.print(HELP);
    }
}
