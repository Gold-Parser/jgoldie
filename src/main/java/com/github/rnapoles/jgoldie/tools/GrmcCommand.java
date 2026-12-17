package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldEngine;
import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.cgt.CgtWriter;
import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.diagnostic.JsonDiagnosticRenderer;
import com.github.rnapoles.jgoldie.diagnostic.RichDiagnosticRenderer;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.io.SourceReader;
import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.CompilerOptions;
import com.github.rnapoles.jgoldie.grmc.DotWriter;
import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.model.Language;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Compiles a GOLD {@code .grm} grammar definition to a {@code .cgt} file. */
public final class GrmcCommand implements Command {

    private static final String HELP = """
            Compiles a GOLD .grm grammar definition file to .cgt

            Usage:   jgoldie grmc [options] <grammar file> [options]
            Example: jgoldie grmc grammar.grm
                     jgoldie grmc grammar.grm -o=output.cgt

            Options:
              --help, /?            Displays this help screen
              -o, --out <filename>  Output filename (default: '<grammar file w/o path or extension>.cgt')
              -v, --verbose         Verbose, displays progress and timings for each step
              -s, --silent          Silent or quiet mode: prints nothing on success or on problems in the
                                    grammar (the exit code tells); not with -v or the diagnostics options
              --gold                Imitate GOLD's output as closely as possible
              --minimize            Merge lexer DFA states that cannot be told apart. The lexer behaves exactly
                                    the same (including where it reports errors) with a smaller table.
              --report              Write a report of the LALR states, their items and actions, and an explanation
                                    of every conflict with a shortest input that causes it, to '<output>.report.txt'
              --dot                 Write Graphviz DOT diagrams: the lexer's NFA ('<output>.nfa.dot') and DFA
                                    ('<output>.dfa.dot', start state marked, accepting states named by their
                                    terminal) and the LALR state graph ('<output>.lalr.dot': shift and goto
                                    edges, reduce rules in boxes with their lookaheads)
              --dot-tree <file>     Parse this sample source with the compiled grammar and write its parse tree
                                    as DOT to '<output>.tree.dot'. The grammar is still saved; the exit code
                                    is 1 if the sample does not lex or parse.

            By default only the number of problems is shown ("0 Error(s), 5 Warning(s)"). To see them
            (all syntax errors are reported rather than the first only, then undefined or unused symbols,
            conflicts and so on; syntax errors list what would have been accepted), choose one of:
              --rich-diagnostics    Each error or warning with the source line and underlines, like a compiler
              --text-diagnostics    One plain line per problem: file(line:column): message
              --json-diagnostics    Print all problems as one JSON document on stdout (for editors and
                                    language servers); nothing else is printed on stdout in this mode
              --max-expected <n>    Name at most n expected tokens in a message; 0 names all (default: 10)
            """;

    @Override public String name() { return "grmc"; }
    @Override public String summary() { return "Compile a GOLD .grm grammar to a .cgt file"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            printHelp(out);
            return 0;
        }
        Options options;
        try {
            options = new Options().flag("help", null).value("out", "-o").flag("verbose", "-v")
                    .flag("silent", "-s").flag("rich-diagnostics", null)
                    .flag("gold", null).flag("minimize", null).flag("report", null).flag("dot", null).value("dot-tree", null)
                    .flag("text-diagnostics", null).flag("json-diagnostics", null).value("max-expected", null)
                    .parse(args);
        } catch (Options.UsageException e) {
            return usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            printHelp(out);
            return 0;
        }
        if (options.positionals().size() != 1) {
            return usageError(err, options.positionals().isEmpty()
                    ? "Must specify a grammar file." : "Must specify only one grammar file.");
        }

        int chosen = (options.isSet("text-diagnostics") ? 1 : 0) + (options.isSet("json-diagnostics") ? 1 : 0)
                + (options.isSet("rich-diagnostics") ? 1 : 0);
        if (chosen > 1) {
            return usageError(err, "Choose one of --rich-diagnostics, --text-diagnostics and --json-diagnostics.");
        }
        if (options.isSet("silent") && (options.isSet("verbose") || options.isSet("text-diagnostics")
                || options.isSet("rich-diagnostics"))) {
            return usageError(err, "--silent cannot be combined with --verbose, --rich-diagnostics or --text-diagnostics.");
        }
        int maxExpected;
        try {
            maxExpected = Integer.parseInt(options.get("max-expected", "10"));
        } catch (NumberFormatException e) {
            return usageError(err, "--max-expected needs a whole number.");
        }
        if (maxExpected < 0) {
            return usageError(err, "--max-expected must not be negative.");
        }
        Mode mode = options.isSet("json-diagnostics") ? Mode.JSON
                : options.isSet("rich-diagnostics") ? Mode.RICH
                : options.isSet("text-diagnostics") ? Mode.TEXT
                : options.isSet("silent") ? Mode.SILENT : Mode.SIMPLE;
        // In JSON mode stdout carries only the JSON; in silent mode nothing is printed.
        PrintStream stdout = out;
        if (mode == Mode.JSON || mode == Mode.SILENT) {
            out = new PrintStream(java.io.OutputStream.nullOutputStream());
        }

        Path grammar = Path.of(options.positionals().get(0));
        Path cgt = Path.of(options.get("out", defaultOutputName(grammar)));
        boolean verbose = options.isSet("verbose");
        boolean dot = options.isSet("dot");
        Path treeSample = options.isSet("dot-tree") ? Path.of(options.get("dot-tree", "")) : null;

        CompilerOptions compilerOptions = CompilerOptions.defaults()
                .withGoldCompatibility(options.isSet("gold"))
                .withMinimizedDfa(options.isSet("minimize"))
                .withReport(options.isSet("report"))
                .withDebugInfo(dot)
                .withProgress(verbose ? out::println : null);
        String text = null;
        try {
            long start = System.nanoTime();
            text = SourceReader.readGrammarFile(grammar);
            CompilationResult result = new GrammarCompiler(compilerOptions).compile(text, grammar.toString());
            if (mode == Mode.JSON) {
                stdout.print(new JsonDiagnosticRenderer().render(result.diagnostics().reports()));
            } else if (result.diagnostics().all().size() > 0) {
                switch (mode) {
                    case TEXT -> out.println(result.diagnostics().summary());
                    case RICH -> {
                        out.print(rich(text, maxExpected).render(result.diagnostics().reports()));
                        out.println(counts(result.diagnostics().reports()));
                    }
                    default -> out.println(counts(result.diagnostics().reports()));
                }
                if (!options.isSet("report") && hasConflicts(result)) {
                    out.println("Run again with --report for an explanation of the conflicts.");
                }
            }
            if (verbose) {
                Language language = result.language();
                out.println("Number of NFA States:  " + result.nfaStateCount());
                out.println("Number of DFA States:  " + language.dfaStates().size()
                        + (options.isSet("minimize")
                                ? " (minimized from " + result.unminimizedDfaStateCount() + ")" : ""));
                out.println("Number of LALR States: " + language.lalrStates().size());
            }
            if (result.report().isPresent()) {
                Path reportFile = Path.of(cgt + ".report.txt");
                out.printf("Saving LALR report to '%s'%n", reportFile);
                Files.writeString(reportFile, result.report().get(), StandardCharsets.UTF_8);
            }
            if (dot) {
                writeDot(Path.of(cgt + ".nfa.dot"), result.debug().orElseThrow().nfaDot(), out);
                writeDot(Path.of(cgt + ".dfa.dot"), result.debug().orElseThrow().dfaDot(), out);
                writeDot(Path.of(cgt + ".lalr.dot"), DotWriter.lalr(result.language()), out);
            }
            out.printf("Saving CGT to '%s'%n", cgt);
            CgtWriter.save(result.language(), cgt);
            if (treeSample != null) {
                var parsed = GoldEngine.of(result.language())
                        .parse(SourceReader.readFile(treeSample), treeSample.toString());
                writeDot(Path.of(cgt + ".tree.dot"), DotWriter.parseTree(result.language(), parsed.root()), out);
            }
            if (verbose) {
                out.println("Total time: " + (System.nanoTime() - start) / 1_000_000 + "ms");
            }
            return 0;
        } catch (GrammarCompileException e) {
            switch (mode) {
                case JSON -> stdout.print(new JsonDiagnosticRenderer().render(e.reports()));
                case RICH -> {
                    err.print(rich(text, maxExpected).render(e.reports()));
                    err.println(counts(e.reports()));
                }
                case TEXT -> err.println(e.getMessage());
                case SIMPLE -> {
                    err.println(counts(e.reports()));
                    err.println("Run again with --rich-diagnostics or --text-diagnostics to see them.");
                }
                case SILENT -> { }
            }
            return 1;
        } catch (GoldieException | IOException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private enum Mode { SILENT, SIMPLE, RICH, TEXT, JSON }

    private static RichDiagnosticRenderer rich(String source, int maxExpected) {
        return new RichDiagnosticRenderer(source, maxExpected).withoutSummary();
    }

    private static String counts(List<Diagnostic> diagnostics) {
        long errors = diagnostics.stream().filter(Diagnostic::isError).count();
        return "%d Error(s), %d Warning(s)".formatted(errors, diagnostics.size() - errors);
    }

    private static boolean hasConflicts(CompilationResult result) {
        return result.diagnostics().all().stream().anyMatch(d ->
                d.message().startsWith("Shift-Reduce conflict") || d.message().startsWith("Reduce-Reduce conflict"));
    }

    private static String defaultOutputName(Path grammar) {
        String name = grammar.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return (dot > 0 ? name.substring(0, dot) : name) + ".cgt";
    }

    private static void writeDot(Path file, String dot, PrintStream out) throws IOException {
        out.printf("Saving DOT to '%s'%n", file);
        Files.writeString(file, dot, StandardCharsets.UTF_8);
    }

    private void printHelp(PrintStream out) {
        out.println(GoldieInfo.header("GRMC: Grammar Compiler"));
        out.println();
        out.print(HELP);
    }

    private int usageError(PrintStream err, String message) {
        err.println(message);
        err.println("Run with --help to see usage.");
        return 1;
    }
}
