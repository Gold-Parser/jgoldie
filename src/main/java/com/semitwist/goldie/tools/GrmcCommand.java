package com.semitwist.goldie.tools;

import com.semitwist.goldie.GoldieInfo;
import com.semitwist.goldie.cgt.CgtWriter;
import com.semitwist.goldie.exception.GoldieException;
import com.semitwist.goldie.grmc.CompilationResult;
import com.semitwist.goldie.grmc.CompilerOptions;
import com.semitwist.goldie.grmc.GrammarCompileException;
import com.semitwist.goldie.grmc.GrammarCompiler;
import com.semitwist.goldie.model.Language;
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

            Usage:   goldie grmc [options] <grammar file> [options]
            Example: goldie grmc grammar.grm
                     goldie grmc grammar.grm -o=output.cgt

            Options:
              --help, /?            Displays this help screen
              -o, --out <filename>  Output filename (default: '<grammar file w/o path or extension>.cgt')
              -v, --verbose         Verbose, displays progress and timings for each step
              --gold                Imitate GOLD's output as closely as possible
              --minimize            Merge lexer DFA states that cannot be told apart. The lexer behaves exactly
                                    the same (including where it reports errors) with a smaller table.
              --report              Write a report of the LALR states, their items and actions, and an explanation
                                    of every conflict with a shortest input that causes it, to '<output>.report.txt'
              --dot                 Output lexer's NFA and DFA to Graphviz DOT format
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
                    .flag("gold", null).flag("minimize", null).flag("report", null).flag("dot", null).parse(args);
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

        Path grammar = Path.of(options.positionals().get(0));
        Path cgt = Path.of(options.get("out", defaultOutputName(grammar)));
        boolean verbose = options.isSet("verbose");
        boolean dot = options.isSet("dot");

        CompilerOptions compilerOptions = CompilerOptions.defaults()
                .withGoldCompatibility(options.isSet("gold"))
                .withMinimizedDfa(options.isSet("minimize"))
                .withReport(options.isSet("report"))
                .withDebugInfo(dot)
                .withProgress(verbose ? out::println : null);
        try {
            long start = System.nanoTime();
            CompilationResult result = new GrammarCompiler(compilerOptions).compileFile(grammar);
            if (result.diagnostics().all().size() > 0) {
                out.println(result.diagnostics().summary());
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
            }
            out.printf("Saving CGT to '%s'%n", cgt);
            CgtWriter.save(result.language(), cgt);
            if (verbose) {
                out.println("Total time: " + (System.nanoTime() - start) / 1_000_000 + "ms");
            }
            return 0;
        } catch (GrammarCompileException e) {
            err.println(e.getMessage());
            return 1;
        } catch (GoldieException | IOException e) {
            err.println(e.getMessage());
            return 1;
        }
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
