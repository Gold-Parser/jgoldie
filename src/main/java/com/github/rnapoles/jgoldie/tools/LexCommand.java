package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldEngine;
import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.diagnostic.RichDiagnosticRenderer;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.io.SourceReader;
import com.github.rnapoles.jgoldie.lexer.LexResult;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.CommentMode;
import com.github.rnapoles.jgoldie.token.Token;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lists the tokens the lexer finds, with their positions and the terminal that accepted each one, without
 * parsing. Meant for debugging terminal patterns.
 */
public final class LexCommand implements Command {

    private static final String HELP = """
            Lists the tokens of a source text with their positions and the accepting terminal,
            without parsing. Use it to debug terminal patterns.

            Usage: jgoldie lex <language> [source-file] [options]
                   jgoldie lex <source-file> --lang <language> [options]

            <language> is a grammar (.grm, compiled on the fly) or a compiled CGT (.cgt). A first
            argument ending in .grm or .cgt is the language; otherwise it is the source file and the
            language comes from --lang, or is inferred from the source's extension like 'parse' does.
            The source is read from the file, from --text, or from standard input if neither is given.

            Examples:
              jgoldie lex lang/calc.grm lang/valid_sample1.calc
              jgoldie lex lang/calc.grm --text "1 + (2 * x)"
              echo "1 + 2" | jgoldie lex lang/calc.cgt --significant

            Output, one token per line:
              line:col-line:col  [start,end)  Symbol  "text"
            Positions are 1-based and the end is exclusive; offsets are 0-based UTF-16 indices.
            Symbols that are not plain terminals show their kind, e.g. 'Whitespace (Whitespace)' or
            'Error (Error)'; tokens inside a comment are tagged 'in line comment' / 'in block comment'.
            The exit code is 1 if the text contains anything the lexer could not tokenize.

            Options:
              --help, /?            Displays this help screen
              -l, --lang <file>     CGT or grammar (.grm) file of the language
              --lang-dir <dir>      Directory to look for language files in
              -e, --text <string>   Lex this text instead of a file (\\n, \\r, \\t and \\\\ are unescaped)
              -s, --significant     Hide whitespace and comments (what the parser would see)
              --errors-only         Print only the tokens the lexer could not recognise
              --no-eof              Don't print the final EOF token
              -w, --watch           Lex again whenever the source or the language file changes, until Ctrl+C
              --ext <ext>           With a folder: only lex files with this extension

            A folder instead of a source file lexes every file in it (and its subfolders), each under
            a '== file ==' header, then prints the totals; the exit code is 1 if any file has lexical
            errors. Files with no language are skipped. With --watch, new and changed files are picked
            up too, and --watch with --text re-lexes the text each time the grammar is saved.
            """;

    @Override public String name() { return "lex"; }
    @Override public String summary() { return "List the tokens of a source text (no parsing), to debug patterns"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            printHelp(out);
            return 0;
        }
        Options options;
        try {
            options = new Options().flag("help", null).value("lang", "-l").value("lang-dir", null)
                    .value("text", "-e").flag("significant", "-s").flag("errors-only", null)
                    .flag("no-eof", null).flag("watch", "-w").value("ext", null).parse(args);
        } catch (Options.UsageException e) {
            return ToolSupport.usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            printHelp(out);
            return 0;
        }

        List<String> positionals = new ArrayList<>(options.positionals());
        Path languageFile = null;
        if (options.isSet("lang")) {
            languageFile = Path.of(options.get("lang", ""));
        } else if (!positionals.isEmpty() && isLanguageFile(positionals.get(0))) {
            languageFile = Path.of(positionals.remove(0));
        }
        if (positionals.size() > 1) {
            return ToolSupport.usageError(err, "Can only specify one source file.");
        }
        if (positionals.size() == 1 && options.isSet("text")) {
            return ToolSupport.usageError(err, "Give either a source file or --text, not both.");
        }
        Path sourceFile = positionals.isEmpty() ? null : Path.of(positionals.get(0));
        boolean folder = sourceFile != null && java.nio.file.Files.isDirectory(sourceFile);
        if (languageFile == null && sourceFile == null) {
            return ToolSupport.usageError(err, "Must specify a language (.grm or .cgt file).");
        }
        boolean fromStdin = sourceFile == null && !options.isSet("text");
        if (options.isSet("watch") && fromStdin) {
            return ToolSupport.usageError(err, "--watch needs a source file, a folder or --text.");
        }
        if (options.isSet("watch") && sourceFile == null && languageFile == null) {
            return ToolSupport.usageError(err, "--watch needs a language file to watch.");
        }
        Path explicitLanguage = languageFile;
        Settings settings = new Settings(options, folder);
        java.util.Set<Path> used = new java.util.LinkedHashSet<>();
        java.util.function.IntSupplier once = () -> {
            if (folder) {
                return runFolder(sourceFile, explicitLanguage, settings, used, out, err);
            }
            Path language = explicitLanguage != null ? explicitLanguage : languageFor(sourceFile, options);
            used.add(language);
            return runOne(language, sourceFile, settings, out, err);
        };
        if (!options.isSet("watch")) {
            return once.getAsInt();
        }
        return WatchSupport.watch(once, () -> {
            java.util.Set<Path> files = new java.util.LinkedHashSet<>(used);
            if (folder) {
                files.addAll(WatchSupport.testCases(sourceFile, options.get("ext", "")));
            } else if (sourceFile != null) {
                files.add(sourceFile);
            }
            return files;
        }, out);
    }

    private record Settings(Options options, boolean folder) {}

    /** The language for a source file when none was named: from --lang-dir and the file's extension. */
    private static Path languageFor(Path sourceFile, Options options) {
        Path langDir = options.isSet("lang-dir")
                ? Path.of(options.get("lang-dir", "")) : LanguageLocator.defaultLangDir();
        Path languageFile = LanguageLocator.inferFor(sourceFile, langDir);
        if (!java.nio.file.Files.exists(languageFile)) {
            Path grammar = LanguageLocator.inferGrammarFor(sourceFile, langDir);
            if (java.nio.file.Files.exists(grammar)) {
                languageFile = grammar;
            }
        }
        return languageFile;
    }

    /** Lexes every file in a folder: a header and the tokens of each, then the totals. */
    private int runFolder(Path folder, Path explicitLanguage, Settings settings, java.util.Set<Path> used,
                          PrintStream out, PrintStream err) {
        int clean = 0;
        int failed = 0;
        int skipped = 0;
        for (Path testCase : WatchSupport.testCases(folder, settings.options().get("ext", ""))) {
            Path language = explicitLanguage != null ? explicitLanguage : languageFor(testCase, settings.options());
            if (!java.nio.file.Files.exists(language)) {
                out.println("== " + testCase + " == skipped, no language found: " + language);
                skipped++;
                continue;
            }
            used.add(language);
            out.println("== " + testCase + " ==");
            if (runOne(language, testCase, settings, out, err) == 0) {
                clean++;
            } else {
                failed++;
            }
        }
        out.println("%d clean, %d with lexical errors, %d skipped".formatted(clean, failed, skipped));
        return failed == 0 ? 0 : 1;
    }

    private int runOne(Path languageFile, Path sourceFile, Settings settings, PrintStream out, PrintStream err) {
        Options options = settings.options();
        try {
            Language language = loadLanguage(languageFile, err);
            if (language == null) {
                return 1;
            }
            String text;
            String name;
            if (options.isSet("text")) {
                text = unescape(options.get("text", ""));
                name = "<text>";
            } else if (sourceFile != null) {
                text = SourceReader.readFile(sourceFile);
                name = sourceFile.toString();
            } else {
                text = SourceReader.decode(System.in.readAllBytes(), "<stdin>");
                name = "<stdin>";
            }
            LexResult result = GoldEngine.of(language).lex(text, name);
            print(result, options.isSet("significant"), options.isSet("errors-only"),
                    !options.isSet("no-eof"), out);
            if (result.hasErrors()) {
                err.println(result.errors().size() + " lexical error(s)");
                return 1;
            }
            return 0;
        } catch (GoldieException | IOException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    /** Loads a CGT, or compiles a grammar and shows its problems like a compiler would; null if it has errors. */
    private static Language loadLanguage(Path file, PrintStream err) {
        if (!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".grm")) {
            return new CgtLanguageLoader().load(file);
        }
        String text = SourceReader.readFile(file);
        try {
            return new GrammarCompiler().compile(text, file.toString()).language();
        } catch (GrammarCompileException e) {
            err.print(new RichDiagnosticRenderer(text).withoutSummary().render(e.reports()));
            err.println("The grammar does not compile, so it cannot be used to lex.");
            return null;
        }
    }

    private static boolean isLanguageFile(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".grm") || lower.endsWith(".cgt");
    }

    private static void print(LexResult result, boolean significantOnly, boolean errorsOnly,
                              boolean showEof, PrintStream out) {
        List<String[]> rows = new ArrayList<>();
        for (Token token : result.tokens()) {
            SymbolType type = token.type();
            boolean trivia = type == SymbolType.WHITESPACE || token.commentMode() != CommentMode.NONE
                    || type == SymbolType.COMMENT_START || type == SymbolType.COMMENT_END
                    || type == SymbolType.COMMENT_LINE;
            boolean show = type == SymbolType.EOF ? showEof && !errorsOnly
                    : errorsOnly ? type == SymbolType.ERROR
                    : !(significantOnly && trivia);
            if (!show) {
                continue;
            }
            rows.add(new String[] {
                    "%d:%d-%d:%d".formatted(token.line(), token.column(), token.endLine(), token.endColumn()),
                    "[%d,%d)".formatted(token.offset(), token.endOffset()),
                    symbolLabel(token),
                    quote(token.toString(com.github.rnapoles.jgoldie.token.TokenToStringMode.FULL))});
        }
        int w0 = width(rows, 0);
        int w1 = width(rows, 1);
        int w2 = width(rows, 2);
        String format = "%-" + w0 + "s  %-" + w1 + "s  %-" + w2 + "s  %s";
        for (String[] row : rows) {
            out.println(String.format(format, row[0], row[1], row[2], row[3]));
        }
    }

    private static String symbolLabel(Token token) {
        String label = token.name();
        if (token.type() != SymbolType.TERMINAL) {
            label += " (" + token.typeName() + ")";
        }
        return switch (token.commentMode()) {
            case NONE -> label;
            case LINE -> label + " in line comment";
            case BLOCK -> label + " in block comment";
        };
    }

    private static int width(List<String[]> rows, int column) {
        return rows.stream().mapToInt(r -> r[column].length()).max().orElse(0);
    }

    /** The text in double quotes, with quotes, backslashes and control characters escaped. */
    static String quote(String text) {
        StringBuilder sb = new StringBuilder("\"");
        text.codePoints().forEach(cp -> {
            switch (cp) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (Character.isISOControl(cp)) {
                        sb.append(String.format("\\u%04X", cp));
                    } else {
                        sb.appendCodePoint(cp);
                    }
                }
            }
        });
        return sb.append('"').toString();
    }

    /** Lets a shell user write a newline or tab in --text: {@code \n}, {@code \r}, {@code \t} and {@code \\}. */
    static String unescape(String text) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length()) {
                char next = text.charAt(i + 1);
                switch (next) {
                    case 'n' -> { sb.append('\n'); i++; }
                    case 'r' -> { sb.append('\r'); i++; }
                    case 't' -> { sb.append('\t'); i++; }
                    case '\\' -> { sb.append('\\'); i++; }
                    default -> sb.append(c);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private void printHelp(PrintStream out) {
        out.println(GoldieInfo.header("Lex"));
        out.println();
        out.print(HELP);
    }
}
