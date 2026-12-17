package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.pebble.PebbleTemplateEngine;
import com.github.rnapoles.jgoldie.template.pebble.PebbleOptions;
import com.github.rnapoles.jgoldie.template.pebble.PebbleTemplateSource;
import com.github.rnapoles.jgoldie.template.pgt.IdCase;
import com.github.rnapoles.jgoldie.template.pgt.IdentifierSettings;
import com.github.rnapoles.jgoldie.template.pgt.TemplateHeader;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;

/** Generates code from a Pebble template and a grammar. */
public final class PebbleCommand implements Command {

    private static final String HELP = """
            Generates code by rendering a Pebble template with the tables of a grammar.

            Usage:   jgoldie pebble [options] <template.peb> <grammar.cgt | grammar.grm>
            Example: jgoldie pebble constants.peb lang/calc.cgt -o Calc.java
                     jgoldie pebble --info constants.peb

            A grammar given as .grm is compiled first; anything else is read as a compiled .cgt file.
            Use 'jgoldie pgt2pebble' to turn a GOLD program template (.pgt) into a Pebble template.

            Options:
              --help, /?              Displays this help screen
              -o, --out <filename>    Output file (default: '<grammar name>.<template's file-extension directive, or txt>')
              --eol <lf|crlf|platform>
                                      Line endings of the generated file (default: platform)
              --charset <name>        Encoding of the generated file (default: UTF-8)
              --id-case <case>        Capitalisation of the identifiers in the model's 'id' variables:
                                      ProperCase (default), Camelcase, Uppercase, Lowercase or None
              --id-separator <text>   Separator between the words of an identifier (default: _)
              --symbol-prefix <text>  Prefix of symbol identifiers (default: Symbol)
              --rule-prefix <text>    Prefix of rule identifiers (default: Rule)
              --no-rule-body          Rule identifiers use only the rule's head, not its body terminals
              --lenient               Unknown variables produce nothing instead of an error
              --info                  Show the template's description instead of generating anything
            """;

    @Override public String name() { return "pebble"; }
    @Override public String summary() { return "Generate code from a Pebble template (.peb) and a grammar"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            printHelp(out);
            return 0;
        }
        Options options;
        try {
            options = new Options().flag("help", null).value("out", "-o").value("eol", null).value("charset", null)
                    .value("id-case", null).value("id-separator", null).value("symbol-prefix", null)
                    .value("rule-prefix", null).flag("no-rule-body", null).flag("lenient", null).flag("info", null).parse(args);
        } catch (Options.UsageException e) {
            return ToolSupport.usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            printHelp(out);
            return 0;
        }
        boolean info = options.isSet("info");
        if (options.positionals().size() != (info ? 1 : 2)) {
            return ToolSupport.usageError(err, info ? "--info needs exactly one template file."
                    : "Expected a Pebble template file and a grammar file.");
        }

        try {
            PebbleTemplateSource template = PebbleTemplateSource.load(Path.of(options.positionals().get(0)));
            if (info) {
                printInfo(template, out);
                return 0;
            }
            PebbleOptions pebbleOptions = pebbleOptions(options);
            Path grammarFile = Path.of(options.positionals().get(1));
            Language language = ToolSupport.loadGrammar(grammarFile, err);
            template.warnings().forEach(err::println);

            Path output = Path.of(options.get("out",
                    ToolSupport.defaultOutputName(grammarFile, template.info().fileExtension())));
            new PebbleTemplateEngine(pebbleOptions).generateToFile(template, language, output);
            out.printf("Saving generated code to '%s'%n", output);
            return 0;
        } catch (GoldieException | IllegalArgumentException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private static PebbleOptions pebbleOptions(Options options) {
        IdentifierSettings defaults = IdentifierSettings.defaults();
        IdentifierSettings identifiers = new IdentifierSettings(
                options.isSet("id-case") ? IdCase.parse(options.get("id-case", "")) : defaults.idCase(),
                options.get("id-separator", defaults.separator()),
                options.get("symbol-prefix", defaults.symbolPrefix()),
                options.get("rule-prefix", defaults.rulePrefix()),
                !options.isSet("no-rule-body"));
        return PebbleOptions.defaults()
                .withLineSeparator(ToolSupport.lineSeparator(options))
                .withCharset(ToolSupport.charset(options))
                .withIdentifiers(identifiers)
                .withStrictVariables(!options.isSet("lenient"));
    }

    private static void printInfo(PebbleTemplateSource template, PrintStream out) {
        TemplateHeader info = template.info();
        out.println("Template       : " + info.templateName());
        out.println("Language       : " + info.language());
        out.println("Engine         : " + info.engineName());
        out.println("System version : " + info.systemVersion());
        out.println("Author         : " + info.author());
        out.println("File extension : " + info.fileExtension());
        if (!info.notes().isEmpty()) {
            out.println("Notes:");
            info.notes().lines().forEach(line -> out.println("  " + line));
        }
        template.warnings().forEach(w -> out.println("Warning: " + w));
    }

    private void printHelp(PrintStream out) {
        out.println(GoldieInfo.header("Pebble Template Generator"));
        out.println();
        out.print(HELP);
    }
}
