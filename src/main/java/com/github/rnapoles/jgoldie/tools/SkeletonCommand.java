package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.pgt.PgtTemplateEngine;
import com.github.rnapoles.jgoldie.template.pgt.GeneratorOptions;
import com.github.rnapoles.jgoldie.template.pgt.ProgramTemplate;
import com.github.rnapoles.jgoldie.template.pgt.RenderSettings;
import com.github.rnapoles.jgoldie.template.pgt.TemplateHeader;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;

/** Creates a skeleton program from a GOLD program template ({@code .pgt}) and a grammar. */
public final class SkeletonCommand implements Command {

    private static final String HELP = """
            Creates a skeleton program for a grammar by expanding a GOLD program template (.pgt).

            Usage:   goldie skeleton [options] <template.pgt> <grammar.cgt | grammar.grm>
            Example: goldie skeleton templates/C-Sharp_-_Calitha.pgt lang/calc.cgt
                     goldie skeleton --info templates/C-Sharp_-_Calitha.pgt

            A grammar given as .grm is compiled first; anything else is read as a compiled .cgt file.

            Options:
              --help, /?            Displays this help screen
              -o, --out <filename>  Output file (default: '<grammar name>.<template's file extension>')
              --eol <lf|crlf|platform>
                                    Line endings of the generated file (default: platform)
              --charset <name>      Encoding of the generated file (default: UTF-8)
              --info                Show the template's description instead of generating anything
            """;

    @Override public String name() { return "skeleton"; }
    @Override public String summary() { return "Generate code from a GOLD program template (.pgt)"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            printHelp(out);
            return 0;
        }
        Options options;
        try {
            options = new Options().flag("help", null).value("out", "-o").value("eol", null)
                    .value("charset", null).flag("info", null).parse(args);
        } catch (Options.UsageException e) {
            return usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            printHelp(out);
            return 0;
        }
        boolean info = options.isSet("info");
        int expected = info ? 1 : 2;
        if (options.positionals().size() != expected) {
            return usageError(err, info ? "--info needs exactly one template file."
                    : "Expected a template file and a grammar file.");
        }

        try {
            ProgramTemplate template = ProgramTemplate.load(Path.of(options.positionals().get(0)));
            if (info) {
                printInfo(template, out);
                return 0;
            }
            GeneratorOptions generatorOptions = generatorOptions(options);
            Path grammarFile = Path.of(options.positionals().get(1));
            Language language = ToolSupport.loadGrammar(grammarFile, err);
            template.warnings().forEach(err::println);

            Path output = Path.of(options.get("out", ToolSupport.defaultOutputName(grammarFile, template.header().fileExtension())));
            new PgtTemplateEngine(generatorOptions).generateToFile(template, language, output);
            out.printf("Saving skeleton program to '%s'%n", output);
            return 0;
        } catch (GoldieException | IllegalArgumentException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private static GeneratorOptions generatorOptions(Options options) {
        return new GeneratorOptions(ToolSupport.lineSeparator(options), ToolSupport.charset(options));
    }

    private static void printInfo(ProgramTemplate template, PrintStream out) {
        TemplateHeader header = template.header();
        RenderSettings settings = template.initialSettings();
        out.println("Template       : " + header.templateName());
        out.println("Language       : " + header.language());
        out.println("Engine         : " + header.engineName());
        out.println("System version : " + header.systemVersion());
        out.println("Author         : " + header.author());
        out.println("File extension : " + header.fileExtension());
        out.println("ID case        : " + settings.idCase());
        out.println("ID separator   : '" + settings.idSeparator() + "'");
        out.println("Symbol prefix  : '" + settings.symbolPrefix() + "'");
        out.println("Rule prefix    : '" + settings.rulePrefix() + "'");
        if (!header.notes().isEmpty()) {
            out.println("Notes:");
            header.notes().lines().forEach(line -> out.println("  " + line));
        }
        template.warnings().forEach(w -> out.println("Warning: " + w));
    }

    private void printHelp(PrintStream out) {
        out.println(GoldieInfo.header("Program Template Skeleton Generator"));
        out.println();
        out.print(HELP);
    }

    private int usageError(PrintStream err, String message) {
        return ToolSupport.usageError(err, message);
    }
}
