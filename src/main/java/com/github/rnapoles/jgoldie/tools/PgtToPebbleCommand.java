package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.template.pebble.PebbleConversion;
import com.github.rnapoles.jgoldie.template.pebble.PgtToPebbleConverter;
import com.github.rnapoles.jgoldie.template.pgt.ProgramTemplate;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Converts a GOLD program template ({@code .pgt}) to a Pebble template. */
public final class PgtToPebbleCommand implements Command {

    private static final String HELP = """
            Converts a GOLD program template (.pgt) to a Pebble template (.peb).

            Usage:   jgoldie pgt2pebble [options] <template.pgt>
            Example: jgoldie pgt2pebble templates/C-Sharp_-_Calitha.pgt -o Calitha.peb
                     jgoldie pebble Calitha.peb lang/calc.cgt

            The Pebble template produces the same text as the .pgt template. Its descriptive
            fields (name, language, file extension...) are kept as '{# @name: value #}' comment lines
            at the top of the file.

            Options:
              --help, /?            Displays this help screen
              -o, --out <filename>  Output file (default: '<template name without extension>.peb')
            """;

    @Override public String name() { return "pgt2pebble"; }
    @Override public String summary() { return "Convert a GOLD program template (.pgt) to a Pebble template"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            printHelp(out);
            return 0;
        }
        Options options;
        try {
            options = new Options().flag("help", null).value("out", "-o").parse(args);
        } catch (Options.UsageException e) {
            return ToolSupport.usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            printHelp(out);
            return 0;
        }
        if (options.positionals().size() != 1) {
            return ToolSupport.usageError(err, "Expected exactly one .pgt template file.");
        }

        Path pgt = Path.of(options.positionals().get(0));
        Path output = Path.of(options.get("out", defaultOutputName(pgt)));
        try {
            PebbleConversion conversion = new PgtToPebbleConverter().convert(ProgramTemplate.load(pgt));
            conversion.warnings().forEach(err::println);
            Files.writeString(output, conversion.text(), StandardCharsets.UTF_8);
            out.printf("Saving Pebble template to '%s'%n", output);
            return 0;
        } catch (GoldieException e) {
            err.println(e.getMessage());
            return 1;
        } catch (IOException e) {
            err.println("Cannot write '%s': %s".formatted(output, e.getMessage()));
            return 1;
        }
    }

    private static String defaultOutputName(Path pgt) {
        String name = pgt.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return (dot > 0 ? name.substring(0, dot) : name) + ".peb";
    }

    private void printHelp(PrintStream out) {
        out.println(GoldieInfo.header("PGT to Pebble Converter"));
        out.println();
        out.print(HELP);
    }
}
