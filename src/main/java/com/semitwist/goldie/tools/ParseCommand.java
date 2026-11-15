package com.semitwist.goldie.tools;

import com.semitwist.goldie.GoldEngine;
import com.semitwist.goldie.GoldieInfo;
import com.semitwist.goldie.ParseResult;
import com.semitwist.goldie.cgt.CgtLanguageLoader;
import com.semitwist.goldie.exception.GoldieException;
import com.semitwist.goldie.exception.LexException;
import com.semitwist.goldie.exception.ParseException;
import com.semitwist.goldie.io.SourceReader;
import com.semitwist.goldie.lexer.LexResult;
import com.semitwist.goldie.model.Language;
import com.semitwist.goldie.model.Symbol;
import com.semitwist.goldie.model.SymbolType;
import com.semitwist.goldie.token.NonTerminalToken;
import com.semitwist.goldie.token.Token;
import com.semitwist.goldie.tools.tree.TokenTreeConverter;
import com.semitwist.goldie.tools.tree.TreeFormatter;
import com.semitwist.goldie.tools.tree.TreeNode;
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

            Usage: goldie parse [options] source-file [options]

            Examples:
                goldie parse lang/valid_sample2.calc
                goldie parse lang/valid_sample2.calc --lang=lang/calc.cgt

            If --lang is not specified, the language directory (--lang-dir, the goldie.lang.dir
            system property, or ./lang) is searched for a CGT file named after the source file's extension.

            --help, /?         Displays this help screen
            -l, --lang <cgt>   CGT file of language (default: "{lang-dir}/{src ext}.cgt")
            --lang-dir <dir>   Directory to look for language files in
            --pto <filename>   Parse tree output filename
            --tko <filename>   Token output filename
            --no-pt            Don't save parse tree
            --no-tk            Don't save tokens
            -p, --pretty       Pretty format output
            -t, --type <type>  Output type: "json" or "xml" (default: "json")
            --debug            Display debug information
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

        Path source = Path.of(options.positionals().get(0));
        Path langDir = options.isSet("lang-dir") ? Path.of(options.get("lang-dir", "")) : LanguageLocator.defaultLangDir();
        Path langFile = options.isSet("lang") ? Path.of(options.get("lang", "")) : LanguageLocator.inferFor(source, langDir);

        String treeOut = options.isSet("no-pt") ? "" : options.get("pto", source + ".pt." + type);
        String tokensOut = options.isSet("no-tk") ? "" : options.get("tko", source + ".tk." + type);
        TreeFormatter formatter = TreeFormatter.of(type, options.isSet("pretty"));

        if (options.isSet("debug")) {
            out.println("Input File: " + source);
            out.println("Language File: " + langFile);
        }

        try {
            Language language = new CgtLanguageLoader().load(langFile);
            return process(source, GoldEngine.of(language), treeOut, tokensOut, formatter, out, err) ? 0 : 1;
        } catch (GoldieException | IOException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private boolean process(Path source, GoldEngine engine, String treeOut, String tokensOut,
                            TreeFormatter formatter, PrintStream out, PrintStream err) throws IOException {
        String text = SourceReader.readFile(source);
        LexResult lexed = engine.lex(text, source.toString());

        if (!tokensOut.isEmpty()) {
            save("Tokens", tokenListTree(lexed, engine.language()), tokensOut, source, lexed, formatter, out);
        }
        if (lexed.hasErrors()) {
            err.println(new LexException(lexed).getMessage());
            return false;
        }

        ParseResult parsed;
        try {
            parsed = engine.parse(lexed);
        } catch (ParseException e) {
            err.println(e.getMessage());
            return false;
        }
        if (!treeOut.isEmpty()) {
            save("Parse Tree", TokenTreeConverter.convert(parsed.root()), treeOut, source, lexed, formatter, out);
        }
        return true;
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
