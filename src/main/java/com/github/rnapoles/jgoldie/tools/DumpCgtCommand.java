package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.model.Language;
import java.io.IOException;
import java.io.PrintStream;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Dumps a CGT file to a human-readable text file. */
public final class DumpCgtCommand implements Command {

    private static final String HELP = """
            Dumps a CGT file to a human-readable text file.

            Usage: jgoldie dumpcgt [options] <inputfile> [options]

            Examples:
              jgoldie dumpcgt language.cgt
              jgoldie dumpcgt language.cgt --out=language.cgt.txt

            Options:
              --help, /?            Displays this help screen
              -o, --out <filename>  Output filename (default is '<inputfile w/o path>.txt')
              -n, --no-filename     Don't include the CGT's filename in the dump
            """;

    @Override public String name() { return "dumpcgt"; }
    @Override public String summary() { return "Dump a CGT file to human-readable text"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            printHelp(out);
            return 0;
        }
        Options options;
        try {
            options = new Options().flag("help", null).value("out", "-o").flag("no-filename", "-n").parse(args);
        } catch (Options.UsageException e) {
            return usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            printHelp(out);
            return 0;
        }
        if (options.positionals().size() != 1) {
            return usageError(err, options.positionals().isEmpty()
                    ? "Must specify an input CGT file." : "Can only specify one input CGT file.");
        }

        Path cgt = Path.of(options.positionals().get(0));
        Path output = Path.of(options.get("out", cgt.getFileName() + ".txt"));
        try {
            Language language = new CgtLanguageLoader().load(cgt);
            try (Writer writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
                new CgtDumper(writer, System.lineSeparator()).dump(language, !options.isSet("no-filename"));
            }
            return 0;
        } catch (GoldieException | IOException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private void printHelp(PrintStream out) {
        out.println(GoldieInfo.header("Dump CGT"));
        out.println();
        out.print(HELP);
    }

    private int usageError(PrintStream err, String message) {
        err.println(message);
        err.println("Run with --help to see usage.");
        return 1;
    }
}
