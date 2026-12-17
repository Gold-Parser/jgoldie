package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldEngine;
import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.ParseReport;
import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.diagnostic.DiagnosticRenderer;
import com.github.rnapoles.jgoldie.diagnostic.JsonDiagnosticRenderer;
import com.github.rnapoles.jgoldie.diagnostic.RichDiagnosticRenderer;
import com.github.rnapoles.jgoldie.diagnostic.TextDiagnosticRenderer;
import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.io.SourceReader;
import com.github.rnapoles.jgoldie.lexer.LexResult;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.NonTerminalToken;
import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.tools.tree.TokenTreeConverter;
import com.github.rnapoles.jgoldie.tools.tree.TreeFormatter;
import com.github.rnapoles.jgoldie.tools.tree.TreeNode;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Parses a source file with a CGT language and saves the tokens and parse tree as JSON or XML. */
public final class ParseCommand implements Command {

    private static final String HELP = """
            Parses a source file according to a cgt file and saves the result.

            Usage: jgoldie parse [options] source-file-or-folder [options]

            Examples:
                jgoldie parse lang/valid_sample2.calc
                jgoldie parse lang/valid_sample2.calc --lang=lang/calc.cgt

            If --lang is not specified, the language directory (--lang-dir, the goldie.lang.dir
            system property, or ./lang) is searched for a CGT file named after the source file's extension
            (or, failing that, a grammar named after it).

            The language may also be a grammar: --lang=lang/calc.grm compiles it on the fly, and any
            problems in the grammar are reported with the diagnostic options below.

            --help, /?         Displays this help screen
            -l, --lang <file>  CGT or grammar (.grm) file of language (default: "{lang-dir}/{src ext}.cgt")
            --lang-dir <dir>   Directory to look for language files in
            --pto <filename>   Parse tree output filename
            --tko <filename>   Token output filename
            --no-pt            Don't save parse tree
            --no-tk            Don't save tokens
            -p, --pretty       Pretty format output
            -t, --type <type>  Output type: "json" or "xml" (default: "json")
            --debug            Display debug information

            Errors: all syntax errors found in the file are reported, not only the first. By default
            each is one line on stderr, followed by the error count.

            --rich-diagnostics  Show each error with the source line and underlines, like a compiler
            --json-diagnostics  Print the errors as one JSON document on stdout (for editors and
                                language servers) instead of text on stderr. Nothing else is printed
                                on stdout in this mode.
            --max-expected <n>  Name at most n expected tokens in a message; 0 names all (default: 10)
            --max-errors <n>    Stop after n errors (default: 100)

            Live mode and test-case folders:
            -w, --watch         Parse again whenever the source or the language file changes, until Ctrl+C
            A folder instead of a source file checks every file in it (and its subfolders): one PASS /
            FAIL line each, then the totals; the exit code is 1 if any failed. Nothing is saved, and
            files with no language (see above) are skipped. With --watch, new and changed files are
            picked up too.
            --ext <ext>         Only check files with this extension (folders only)
            """;

    @Override public String name() { return "parse"; }
    @Override public String summary() { return "Parse a source file and save tokens / parse tree as JSON or XML"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            printHelp(out);
            return 0;
        }
        Options options;
        try {
            options = new Options()
                    .flag("help", null).value("lang", "-l").value("lang-dir", null)
                    .value("pto", null).value("tko", null)
                    .flag("no-pt", null).flag("no-tk", null)
                    .flag("pretty", "-p").value("type", "-t").flag("debug", null)
                    .flag("rich-diagnostics", null).flag("json-diagnostics", null)
                    .value("max-expected", null).value("max-errors", null)
                    .flag("watch", "-w").value("ext", null)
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
                    ? "Must specify a source file." : "Can only specify one source file.");
        }
        String type = options.get("type", "json");
        if (!type.equals("json") && !type.equals("xml")) {
            return usageError(err, "Valid output types are 'json' and 'xml', not '%s'.".formatted(type));
        }

        int maxExpected;
        int maxErrors;
        try {
            maxExpected = Integer.parseInt(options.get("max-expected", "10"));
            maxErrors = Integer.parseInt(options.get("max-errors", "100"));
        } catch (NumberFormatException e) {
            return usageError(err, "--max-expected and --max-errors need a whole number.");
        }
        if (maxExpected < 0 || maxErrors < 1) {
            return usageError(err, "--max-expected must not be negative and --max-errors must be at least 1.");
        }
        Mode mode = options.isSet("json-diagnostics") ? Mode.JSON
                : options.isSet("rich-diagnostics") ? Mode.RICH : Mode.TEXT;

        Path input = Path.of(options.positionals().get(0));
        boolean folder = Files.isDirectory(input);
        if (folder && (options.isSet("pto") || options.isSet("tko"))) {
            return usageError(err, "--pto and --tko name one file, so they cannot be used with a folder.");
        }
        if (folder && mode == Mode.JSON) {
            return usageError(err, "--json-diagnostics is for one file; a folder prints one report per file.");
        }
        Run run = new Run(options, type, new Reporting(mode, maxExpected, maxErrors), folder);
        java.util.Set<Path> languagesUsed = new java.util.LinkedHashSet<>();
        java.util.function.IntSupplier once = () -> folder
                ? runFolder(input, run, languagesUsed, out, err)
                : runFile(input, run, languagesUsed, out, err);
        if (!options.isSet("watch")) {
            return once.getAsInt();
        }
        return WatchSupport.watch(once, () -> {
            java.util.Set<Path> files = new java.util.LinkedHashSet<>();
            if (folder) {
                files.addAll(WatchSupport.testCases(input, options.get("ext", "")));
            } else {
                files.add(input);
            }
            files.addAll(languagesUsed);
            return files;
        }, out);
    }

    /** What one invocation was asked to do, apart from which file. */
    private record Run(Options options, String type, Reporting reporting, boolean folder) {}

    private Path languageFor(Path source, Options options) {
        Path langDir = options.isSet("lang-dir") ? Path.of(options.get("lang-dir", "")) : LanguageLocator.defaultLangDir();
        Path langFile = options.isSet("lang") ? Path.of(options.get("lang", "")) : LanguageLocator.inferFor(source, langDir);
        if (!options.isSet("lang") && !Files.exists(langFile)) {
            Path grammarFile = LanguageLocator.inferGrammarFor(source, langDir);
            if (Files.exists(grammarFile)) {
                langFile = grammarFile;
            }
        }
        return langFile;
    }

    /** Checks every test case in a folder (nothing is saved): one PASS or FAIL line each, then the totals. */
    private int runFolder(Path folder, Run run, java.util.Set<Path> languagesUsed, PrintStream out, PrintStream err) {
        List<Path> cases = WatchSupport.testCases(folder, run.options().get("ext", ""));
        int passed = 0;
        int failed = 0;
        int skipped = 0;
        for (Path testCase : cases) {
            Path language = languageFor(testCase, run.options());
            if (!Files.exists(language)) {
                out.println("SKIP " + testCase + " (no language found: " + language + ")");
                skipped++;
                continue;
            }
            int code = runFile(testCase, run, languagesUsed, out, err);
            out.println((code == 0 ? "PASS " : "FAIL ") + testCase);
            if (code == 0) {
                passed++;
            } else {
                failed++;
            }
        }
        out.println("%d passed, %d failed, %d skipped".formatted(passed, failed, skipped));
        return failed == 0 ? 0 : 1;
    }

    private int runFile(Path source, Run run, java.util.Set<Path> languagesUsed, PrintStream out, PrintStream err) {
        Options options = run.options();
        Reporting reporting = run.reporting();
        String type = run.type();
        Path langFile = languageFor(source, options);
        languagesUsed.add(langFile);

        String treeOut = options.isSet("no-pt") || run.folder() ? "" : options.get("pto", source + ".pt." + type);
        String tokensOut = options.isSet("no-tk") || run.folder() ? "" : options.get("tko", source + ".tk." + type);
        TreeFormatter formatter = TreeFormatter.of(type, options.isSet("pretty"));

        // In JSON mode stdout carries only the JSON, so progress messages go nowhere.
        PrintStream progress = reporting.mode() == Mode.JSON
                ? new PrintStream(java.io.OutputStream.nullOutputStream()) : out;
        if (options.isSet("debug")) {
            progress.println("Input File: " + source);
            progress.println("Language File: " + langFile);
        }

        try {
            Language language = loadLanguage(langFile, reporting, out, err);
            if (language == null) {
                return 1;
            }
            return process(source, GoldEngine.of(language), treeOut, tokensOut,
                    formatter, reporting, progress, out, err) ? 0 : 1;
        } catch (GoldieException | IOException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private enum Mode { TEXT, RICH, JSON }

    /** Loads a CGT, or compiles a grammar and reports its problems; null if the grammar has errors. */
    private static Language loadLanguage(Path file, Reporting reporting, PrintStream out, PrintStream err)
            throws IOException {
        if (!file.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".grm")) {
            return new CgtLanguageLoader().load(file);
        }
        String text = SourceReader.readFile(file);
        DiagnosticRenderer renderer = switch (reporting.mode()) {
            case JSON -> new JsonDiagnosticRenderer();
            case RICH -> new RichDiagnosticRenderer(text, reporting.maxExpected()).withoutSummary();
            case TEXT -> new TextDiagnosticRenderer();
        };
        try {
            CompilationResult result = new GrammarCompiler().compile(text, file.toString());
            if (reporting.mode() != Mode.JSON && !result.diagnostics().reports().isEmpty()) {
                err.print(renderer.render(result.diagnostics().reports()));
            }
            return result.language();
        } catch (GrammarCompileException e) {
            if (reporting.mode() == Mode.JSON) {
                out.print(renderer.render(e.reports()));
            } else {
                err.print(renderer.render(e.reports()));
                long n = e.reports().stream().filter(Diagnostic::isError).count();
                err.println(n + " Error(s) in the grammar");
            }
            return null;
        }
    }

    private record Reporting(Mode mode, int maxExpected, int maxErrors) {}

    private boolean process(Path source, GoldEngine engine, String treeOut, String tokensOut,
                            TreeFormatter formatter, Reporting reporting, PrintStream progress,
                            PrintStream out, PrintStream err) throws IOException {
        String text = SourceReader.readFile(source);
        LexResult lexed = engine.lex(text, source.toString());

        if (!tokensOut.isEmpty()) {
            save("Tokens", tokenListTree(lexed, engine.language()), tokensOut, source, lexed, formatter, progress);
        }
        ParseReport report = engine.check(lexed);
        if (!report.succeeded()) {
            report(report, reporting, out, err);
            return false;
        }
        if (reporting.mode() == Mode.JSON) {
            out.print(new JsonDiagnosticRenderer().render(report.diagnostics()));
        }
        if (!treeOut.isEmpty()) {
            save("Parse Tree", TokenTreeConverter.convert(report.root()), treeOut, source, lexed, formatter, progress);
        }
        return true;
    }

    private void report(ParseReport report, Reporting reporting, PrintStream out, PrintStream err) {
        List<Diagnostic> diagnostics = report.diagnostics();
        if (diagnostics.size() > reporting.maxErrors()) {
            diagnostics = diagnostics.subList(0, reporting.maxErrors());
        }
        switch (reporting.mode()) {
            case JSON -> out.print(new JsonDiagnosticRenderer().render(diagnostics));
            case RICH -> err.print(new RichDiagnosticRenderer(report.source(), reporting.maxExpected())
                    .render(diagnostics));
            case TEXT -> {
                DiagnosticRenderer text = new TextDiagnosticRenderer(reporting.maxExpected());
                err.print(text.render(diagnostics));
                err.println(report.errorCount() + " Error(s)");
            }
        }
    }

    /** Wraps the flat token list in a synthetic "Tokens" non-terminal so it can be serialised as a tree. */
    private static TreeNode tokenListTree(LexResult lexed, Language language) {
        Symbol tokensSymbol = new Symbol("Tokens", SymbolType.NON_TERMINAL, -1);
        Token root = new NonTerminalToken(tokensSymbol, lexed.tokens(), -1);
        return TokenTreeConverter.convert(root);
    }

    private void save(String label, TreeNode root, String outFile, Path source, LexResult lexed,
                      TreeFormatter formatter, PrintStream out) throws IOException {
        out.printf("Saving %s (%s)...", label, outFile);
        root.attribute("file", source.toString()).attribute("parseTreeMode", "true").attribute("source", lexed.source());
        Files.writeString(Path.of(outFile), root.format(formatter), StandardCharsets.UTF_8);
        out.println("Done!");
    }

    private void printHelp(PrintStream out) {
        out.println(GoldieInfo.header("Parse"));
        out.println();
        out.print(HELP);
    }

    private int usageError(PrintStream err, String message) {
        err.println(message);
        err.println("Run with --help to see usage.");
        return 1;
    }
}
