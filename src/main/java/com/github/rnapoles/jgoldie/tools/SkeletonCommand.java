package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.grmc.CompilerOptions;
import com.github.rnapoles.jgoldie.grmc.ConflictPolicy;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.GenerationOptions;
import com.github.rnapoles.jgoldie.template.IdentifierOverrides;
import com.github.rnapoles.jgoldie.template.Template;
import com.github.rnapoles.jgoldie.template.TemplateEngineInterface;
import com.github.rnapoles.jgoldie.template.TemplateEngineRegistry;
import com.github.rnapoles.jgoldie.template.pgt.IdCase;
import com.github.rnapoles.jgoldie.template.pgt.TemplateHeader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Generates code by applying a template to a grammar. The template engine is chosen by the template's file
 * extension (see {@link TemplateEngineRegistry}); the command also describes and lists templates.
 */
public final class SkeletonCommand implements Command {

    private static final String HELP = """
            Generates source code (constants, case statements, table dumps, a starter program, ...)
            by applying a template to a compiled grammar: a GOLD program template (.pgt) or a Pebble
            template (.peb, e.g. Constants.java.peb; see 'jgoldie pgt2pebble').

            Usage: jgoldie skeleton <grammar> <template> [options]
                   jgoldie skeleton --info <template>
                   jgoldie skeleton --list [--templates-dir <dir>] [filters] [--markdown <file>]

            Arguments:
              <grammar>              A .grm source (compiled in memory, as 'jgoldie grmc' would), or a
                                     compiled grammar table: a .cgt file
              <template>             Template file (supported: %s)

            Options:
              -o, --output <file>    Output file (default: next to the grammar, named after it, with the
                                     extension the template asks for)
              --id-case <case>       Capitalisation of the identifiers in the model's 'id' variables:
                                     ProperCase (default), Camelcase, Uppercase, Lowercase or None
                                     (they override what a .pgt template sets itself)
              --id-separator <text>  Separator between the words of an identifier (default: _)
              --symbol-prefix <text> Prefix of symbol identifiers (default: Symbol)
              --rule-prefix <text>   Prefix of rule identifiers (default: Rule)
              --no-rule-body         Rule identifiers use only the rule's head, not its body terminals
              --lenient              Unknown variables produce nothing instead of an error
                                     (Pebble templates)
              --eol <lf|crlf|platform>
                                     Line endings of the generated file (default: platform)
              --charset <name>       Encoding of the generated file (default: UTF-8)
              --conflicts <policy>   For a .grm grammar: shift (default; conflicts are warnings,
                                     shift/reduce is resolved as shift) or strict (a conflict is an error)
              --minimize             Merge lexer DFA states that cannot be told apart. The lexer behaves
                                     exactly the same (including where it reports errors) with a smaller table.
              --gold                 Imitate GOLD's output as closely as possible when compiling a .grm
                                     (symbol order, depth-first DFA state numbers). Use generated constants
                                     instead of fixed indices: renaming or adding symbols or rules changes
                                     the numbers.
              --info                 Show the template's description (name, language, engine, author, file
                                     extension, notes and, for .pgt, identifier settings) instead of
                                     generating anything. Takes only the template.
              --list                 List the templates in the templates directory (all of them, unless
                                     filtered) as a table sorted by language, instead of generating anything.
                                     The filters and --markdown imply --list.
              --templates-dir <dir>  Directory to list (default: templates)
              --language <name>      Only templates for this language, e.g. 'C' (ignores case)
              --engine <name>        Only templates for this engine, e.g. 'Kessels Engine'
              --system-version <v>   Only templates for this engine system version, e.g. '1.0'
              --file <text>          Only templates whose file name contains the text
              --markdown <file>      Also write the listing to a Markdown table file, sorted by language
              -h, --help             Show this help

            Exit codes: 0 success, 1 generation failed, 2 invalid usage.
            """;

    private static final int EXIT_FAILED = 1;
    private static final int EXIT_USAGE = 2;

    private final TemplateEngineRegistry registry;

    public SkeletonCommand() {
        this(TemplateEngineRegistry.standard());
    }

    public SkeletonCommand(TemplateEngineRegistry registry) {
        this.registry = registry;
    }

    @Override public String name() { return "skeleton"; }
    @Override public String summary() { return "Generate code from a template (.pgt, .peb) and a grammar"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            printHelp(out);
            return 0;
        }
        Options options;
        try {
            options = new Options().flag("help", "-h")
                    .value("output", "-o")
                    .value("id-case", null).value("id-separator", null).value("symbol-prefix", null)
                    .value("rule-prefix", null).value("eol", null).value("charset", null)
                    .value("conflicts", null).flag("no-rule-body", null).flag("lenient", null).flag("minimize", null).flag("gold", null)
                    .flag("info", null).flag("list", null).value("templates-dir", null)
                    .value("language", null).value("engine", null).value("system-version", null)
                    .value("file", null).value("markdown", null)
                    .parse(args);
        } catch (Options.UsageException e) {
            return usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            printHelp(out);
            return 0;
        }
        boolean info = options.isSet("info");
        boolean list = isListing(options);
        if (info && list) {
            return usageError(err, "--info cannot be combined with --list or its filters.");
        }
        int expected = info ? 1 : list ? 0 : 2;
        if (options.positionals().size() != expected) {
            return usageError(err, info ? "--info needs exactly one template file."
                    : list ? "--list takes no file arguments."
                    : "Expected a grammar file and a template file.");
        }

        try {
            if (info) {
                return describe(Path.of(options.positionals().get(0)), out);
            }
            if (list) {
                return list(options, out, err);
            }
            return generate(options, out, err);
        } catch (Options.UsageException e) {
            return usageError(err, e.getMessage());
        } catch (GoldieException | IllegalArgumentException e) {
            err.println(e.getMessage());
            return EXIT_FAILED;
        }
    }

    private static boolean isListing(Options options) {
        return List.of("list", "markdown", "language", "engine", "system-version", "file", "templates-dir")
                .stream().anyMatch(options::isSet);
    }

    private int generate(Options options, PrintStream out, PrintStream err) {
        Path grammarFile = Path.of(options.positionals().get(0));
        Path templateFile = Path.of(options.positionals().get(1));
        GenerationOptions generationOptions;
        CompilerOptions compilerOptions;
        try {
            generationOptions = generationOptions(options);
            compilerOptions = CompilerOptions.defaults()
                    .withGoldCompatibility(options.isSet("gold"))
                    .withMinimizedDfa(options.isSet("minimize"))
                    .withConflictPolicy(ConflictPolicy.parse(options.get("conflicts", "shift")));
        } catch (IllegalArgumentException e) {
            return usageError(err, e.getMessage());
        }

        TemplateEngineInterface engine = registry.require(templateFile);
        Template template = engine.load(templateFile);
        Language language = ToolSupport.loadGrammar(grammarFile, compilerOptions, err);
        template.warnings().forEach(err::println);

        Path output = outputFile(options, grammarFile, template);
        engine.generateToFile(template, language, output, generationOptions);
        out.printf("Saving skeleton program to '%s'%n", output);
        return 0;
    }

    /** {@code --output}; by default next to the grammar, named after it, with the template's extension. */
    private static Path outputFile(Options options, Path grammarFile, Template template) {
        if (options.isSet("output")) {
            return Path.of(options.get("output", ""));
        }
        String name = ToolSupport.defaultOutputName(grammarFile, template.header().fileExtension());
        Path folder = grammarFile.getParent();
        return folder == null ? Path.of(name) : folder.resolve(name);
    }

    private static GenerationOptions generationOptions(Options options) {
        IdentifierOverrides identifiers = new IdentifierOverrides(
                options.isSet("id-case") ? idCase(options.get("id-case", "")) : null,
                options.get("id-separator", null),
                options.get("symbol-prefix", null),
                options.get("rule-prefix", null),
                options.isSet("no-rule-body") ? Boolean.FALSE : null);
        return GenerationOptions.defaults()
                .withLineSeparator(ToolSupport.lineSeparator(options))
                .withCharset(ToolSupport.charset(options))
                .withIdentifiers(identifiers)
                .withStrictVariables(!options.isSet("lenient"));
    }

    /** {@link IdCase#parse} accepts anything (unknown names mean {@code None}); on the command line a typo is an error. */
    private static IdCase idCase(String name) {
        if (!List.of("propercase", "camelcase", "uppercase", "lowercase", "none").contains(name.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException(
                    "--id-case must be ProperCase, Camelcase, Uppercase, Lowercase or None, not '" + name + "'");
        }
        return IdCase.parse(name);
    }

    private int describe(Path templateFile, PrintStream out) {
        Template template = registry.require(templateFile).load(templateFile);
        TemplateHeader header = template.header();
        out.println("Template       : " + header.templateName());
        out.println("Language       : " + header.language());
        out.println("Engine         : " + header.engineName());
        out.println("System version : " + header.systemVersion());
        out.println("Author         : " + header.author());
        out.println("File extension : " + header.fileExtension());
        for (Map.Entry<String, String> setting : template.settings().entrySet()) {
            out.println("%-15s: %s".formatted(setting.getKey(), setting.getValue()));
        }
        if (!header.notes().isEmpty()) {
            out.println("Notes:");
            header.notes().lines().forEach(line -> out.println("  " + line));
        }
        template.warnings().forEach(w -> out.println("Warning: " + w));
        return 0;
    }

    private int list(Options options, PrintStream out, PrintStream err) {
        TemplateCatalog.Filter filter = new TemplateCatalog.Filter(options.get("language", null),
                options.get("engine", null), options.get("system-version", null), options.get("file", null));
        TemplateCatalog catalog = TemplateCatalog.scan(
                Path.of(options.get("templates-dir", "templates")), registry, filter, err);
        if (catalog.isEmpty()) {
            out.println("No templates found.");
        } else {
            out.print(catalog.table());
        }
        if (options.isSet("markdown")) {
            Path markdown = Path.of(options.get("markdown", ""));
            try {
                Files.writeString(markdown, catalog.markdown(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new GoldieException("Cannot write '%s': %s".formatted(markdown, e.getMessage()), e);
            }
            out.printf("Saving template list to '%s'%n", markdown);
        }
        return 0;
    }

    private void printHelp(PrintStream out) {
        out.println(GoldieInfo.header("Skeleton Generator"));
        out.println();
        out.print(HELP.formatted(registry.supportedExtensions()));
    }

    private static int usageError(PrintStream err, String message) {
        ToolSupport.usageError(err, message);
        return EXIT_USAGE;
    }
}
