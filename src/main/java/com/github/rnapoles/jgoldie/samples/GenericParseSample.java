package com.github.rnapoles.jgoldie.samples;

import com.github.rnapoles.jgoldie.GoldEngine;
import com.github.rnapoles.jgoldie.ParseResult;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.exception.ParseException;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.tools.Command;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;

/** Parses any source file with any CGT language and prints basic facts about both. */
public final class GenericParseSample implements Command {

    @Override public String name() { return "generic-parse"; }
    @Override public String summary() { return "Sample: parse a file with any CGT and show basic info"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.size() != 2) {
            out.println("Usage: jgoldie generic-parse source_file gold_cgt_file");
            out.println();
            out.println("Sample: jgoldie generic-parse lang/valid_sample2.calc lang/calc.cgt");
            return 1;
        }
        Path sourceFile = Path.of(args.get(0));
        try {
            GoldEngine engine = GoldEngine.fromCgt(Path.of(args.get(1)));
            describe(engine.language(), out);
            ParseResult result;
            try {
                result = engine.parseFile(sourceFile);
            } catch (ParseException e) {
                out.println(e.getMessage());
                return 1;
            }
            describe(result, out);
            return 0;
        } catch (GoldieException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private static void describe(Language lang, PrintStream out) {
        out.println("Grammar Info:");
        out.println("File:    " + lang.filename());
        out.println("Name:    " + lang.name());
        out.println("Version: " + lang.version());
        out.println("Author:  " + lang.author());
        out.println("About:   " + lang.about());
        out.println();
    }

    private static void describe(ParseResult result, PrintStream out) {
        Token root = result.root();
        out.println("Root of parse tree:");
        out.println("  type: " + root.typeName());
        out.println("  name: " + root.name());
        out.println();

        describeLeaf("First terminal in parse tree:", root.firstLeaf(), out);
        describeLeaf("Last terminal in parse tree:", root.lastLeaf(), out);

        out.printf("Root of parse tree has %d child node(s):%n", root.length());
        for (int i = 0; i < root.length(); i++) {
            Token child = root.child(i);
            if (child.type() == SymbolType.NON_TERMINAL) {
                out.printf("  Node index %d is a NonTerminal '%s' with %d child node(s)%n", i, child.name(), child.length());
                out.printf("    and content '%s'%n", child);
                out.println("    and raw content:");
                out.println(result.source().substring(child.srcIndexStart(), child.srcIndexEnd()));
            } else {
                out.printf("  Node index %d is a %s '%s'%n", i, child.typeName(), child.name());
            }
        }
    }

    private static void describeLeaf(String title, Token leaf, PrintStream out) {
        out.println(title);
        out.println("  type: " + leaf.typeName());
        out.println("  name: " + leaf.name());
        out.println("  content: '" + leaf + "'");
        out.println("  line: " + leaf.line());
        out.println();
    }
}
