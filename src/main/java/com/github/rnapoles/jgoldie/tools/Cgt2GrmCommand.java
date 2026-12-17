package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.grmc.GrammarDecompiler;
import com.github.rnapoles.jgoldie.model.Language;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Rebuilds a GOLD grammar (.grm) from a compiled CGT file. */
public final class Cgt2GrmCommand implements Command {

    private static final String HELP = """
            Rebuild a GOLD grammar (.grm) from a compiled CGT v1.0 file.

            A CGT keeps the rules and the lexer's automaton but not the grammar's text: the
            terminals' patterns are derived from the automaton, and set names, comments and layout
            are new. Compiling the result gives a language that scans and parses the same way.

            Usage: jgoldie cgt2grm [options] <inputfile> [options]

            Examples:
              jgoldie cgt2grm calc.cgt                   writes ./calc.grm
              jgoldie cgt2grm calc.cgt -o rebuilt.grm
              jgoldie cgt2grm calc.cgt -o -              prints the grammar on screen

            Options:
              -o, --out <filename>  Output filename (default is '<inputfile w/o path or extension>.grm'
                                    in the current directory; '-' means the screen)
              --force               Overwrite the output file if it exists (by default it is refused,
                                    so that the original grammar is not replaced by accident)
              --no-comments         Leave out the explanatory comments
              -h, --help, /?        Displays this help screen

            Exit code: 0 = done, 1 = done but some terminals could not be rebuilt (see the
            warnings), 2 = usage error, unreadable file or output file exists.
            """;

    @Override public String name() { return "cgt2grm"; }
    @Override public String summary() { return "Rebuild a .grm grammar from a compiled CGT file"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            out.print(HELP);
            return 0;
        }
        Options options;
        try {
            options = new Options().flag("help", "-h").value("out", "-o").flag("force", null)
                    .flag("no-comments", null).parse(args);
        } catch (Options.UsageException e) {
            return usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            out.print(HELP);
            return 0;
        }
        if (options.positionals().size() != 1) {
            return usageError(err, options.positionals().isEmpty()
                    ? "Must specify an input CGT file." : "Can only specify one input CGT file.");
        }
        Path input = Path.of(options.positionals().get(0));
        String target = options.isSet("out") ? options.get("out", "") : defaultName(input);
        boolean toScreen = target.equals("-");
        Path output = toScreen ? null : Path.of(target);
        if (output != null && Files.exists(output) && !options.isSet("force")) {
            err.println("The output file already exists: " + output + " (use --force to overwrite it).");
            return 2;
        }
        try {
            Language language = new CgtLanguageLoader().load(input);
            GrammarDecompiler.Result result = GrammarDecompiler.decompile(language, input.getFileName().toString(),
                    !options.isSet("no-comments"));
            String text = result.text().replace("\n", System.lineSeparator());
            if (toScreen) {
                out.print(text);
            } else {
                Files.writeString(output, text, StandardCharsets.UTF_8);
                out.println("Saved grammar to " + output);
            }
            result.warnings().forEach(w -> err.println("Warning: " + w));
            return result.warnings().isEmpty() ? 0 : 1;
        } catch (GoldieException | IOException e) {
            err.println("Cannot rebuild the grammar: " + e.getMessage());
            return 2;
        }
    }

    private static String defaultName(Path input) {
        String name = input.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return (dot > 0 ? name.substring(0, dot) : name) + ".grm";
    }

    private int usageError(PrintStream err, String message) {
        err.println(message);
        err.println("Run with --help to see usage.");
        return 2;
    }
}
