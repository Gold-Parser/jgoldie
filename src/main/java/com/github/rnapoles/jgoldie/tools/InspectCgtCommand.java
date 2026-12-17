package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.cgt.CgtInspector;
import com.github.rnapoles.jgoldie.cgt.CgtInspector.Section;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Dumps every record of a CGT file as a tree, checks it, or compares two CGT files. */
public final class InspectCgtCommand implements Command {

    private static final String HELP = """
            Dump every record of a GOLD Parser cgt v1.0 file as a tree.

            Usage:

              jgoldie inspect-cgt [options] <inputfile> [options]
              jgoldie inspect-cgt grammar.cgt                  tree on screen
              jgoldie inspect-cgt grammar.cgt -o grammar.txt   tree in a UTF-8 file
              jgoldie inspect-cgt grammar.cgt --group --raw --ascii
              jgoldie inspect-cgt a.cgt --diff b.cgt           only the differences

            Options:
              -o, --out <filename>  Write the tree to this UTF-8 file instead of the screen
              --no-filename       Don't include the CGT's filename in the dump
              --group             group records by type instead of file order
              --raw               also show every raw field value of each record
              --no-resolve        show bare indices instead of names
              --ascii             draw the tree with plain ASCII characters
              --diff FILE2        compare file.cgt (A) with FILE2 (B) and dump only
                                  the differences, as a tree
              --diff-index        with --diff: match records by their index instead
                                  of by name
              -p, --parameters    parameters
              -s, --symbols       all symbols with their type
              -t, --terminals     terminals
              -n, --nonterminals  nonterminals, with their rule counts
              -r, --rules         rules (productions)
              -d, --dfa           DFA (lexer) states, with the character sets
              -l, --lalr          LALR (parser) states
              -f, --flags         single-lexeme terminals, rule simplification flags
              -c, --check         integrity check (dangling indices, EOF/Error symbols ...)
              -a, --all           all sections above except --summary
              --summary           file, header and a count of each table

              Without any of the section options everything is shown, including --summary.

              --state N           with --dfa / --lalr: only state number N
              --full              do not shorten long character-set lists
              --check-all         with --check: list every finding, not 25 per kind
              -h, --help, /?      show this help

            Exit code (dump): 0 = whole file parsed, 1 = parsing stopped early (the
            partial tree is still printed), 2 = usage error or unreadable file.
            Exit code (--diff): 0 = no differences, 1 = differences found or a file
            stopped parsing early, 2 = usage error or unreadable file.

            --diff marks records only in B with [+], only in A with [-], and
            records that differ with [~] (lines: - from A, + from B).
            By default records are matched by name (symbols by name + type, rules by
            their text, character sets by their ranges, parameters by name); DFA and
            LALR states are matched by state number. --diff-index matches every
            record by its index instead.
            """;

    @Override public String name() { return "inspect-cgt"; }
    @Override public String summary() { return "Show every record of a CGT file as a tree, check it, or diff two files"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            out.print(HELP);
            return 0;
        }
        Options options;
        try {
            options = new Options().flag("help", "-h").value("out", "-o").flag("no-filename", null)
                    .flag("group", null).flag("raw", null).flag("no-resolve", null).flag("ascii", null)
                    .value("diff", null).flag("diff-index", null)
                    .flag("parameters", "-p").flag("symbols", "-s").flag("terminals", "-t")
                    .flag("nonterminals", "-n").flag("rules", "-r").flag("dfa", "-d").flag("lalr", "-l")
                    .flag("flags", "-f").flag("check", "-c").flag("all", "-a").flag("summary", null)
                    .value("state", null).flag("full", null).flag("check-all", null)
                    .parse(args);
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
        int state = -1;
        if (options.isSet("state")) {
            try {
                state = Integer.parseInt(options.get("state", ""));
            } catch (NumberFormatException e) {
                return usageError(err, "--state needs a whole number.");
            }
            if (state < 0) {
                return usageError(err, "--state must not be negative.");
            }
        }
        if (options.isSet("diff-index") && !options.isSet("diff")) {
            return usageError(err, "--diff-index only works together with --diff.");
        }

        Set<Section> sections = EnumSet.noneOf(Section.class);
        select(options, sections, "parameters", Section.PARAMETERS);
        select(options, sections, "symbols", Section.SYMBOLS);
        select(options, sections, "terminals", Section.TERMINALS);
        select(options, sections, "nonterminals", Section.NONTERMINALS);
        select(options, sections, "rules", Section.RULES);
        select(options, sections, "dfa", Section.DFA);
        select(options, sections, "lalr", Section.LALR);
        select(options, sections, "flags", Section.FLAGS);
        select(options, sections, "check", Section.CHECK);
        select(options, sections, "summary", Section.SUMMARY);
        if (options.isSet("all")) {
            sections.addAll(EnumSet.complementOf(EnumSet.of(Section.SUMMARY)));
        }
        if (state >= 0 && sections.stream().noneMatch(s -> s == Section.DFA || s == Section.LALR)) {
            sections.add(Section.DFA);
            sections.add(Section.LALR);
        }
        if (options.isSet("diff")) {
            sections.removeAll(EnumSet.of(Section.FLAGS, Section.CHECK));
        }

        // A screen that cannot show the drawing characters gets plain ASCII (a file is always UTF-8).
        boolean ascii = options.isSet("ascii")
                || (!options.isSet("out") && !out.charset().newEncoder().canEncode("├─└│→…↔"));
        CgtInspector.Settings settings = new CgtInspector.Settings(sections, options.isSet("group"),
                options.isSet("raw"), !options.isSet("no-resolve"), ascii,
                options.isSet("diff-index"), options.isSet("full"), options.isSet("check-all"), state,
                !options.isSet("no-filename"));

        Path input = Path.of(options.positionals().get(0));
        try {
            byte[] bytes = Files.readAllBytes(input);
            CgtInspector.Result result;
            if (options.isSet("diff")) {
                Path other = Path.of(options.get("diff", ""));
                result = CgtInspector.diff(bytes, input.toString(), Files.readAllBytes(other), other.toString(), settings);
            } else {
                result = CgtInspector.inspect(bytes, input.toString(), settings);
            }
            if (options.isSet("out")) {
                Files.writeString(Path.of(options.get("out", "")),
                        result.text().replace("\n", System.lineSeparator()), StandardCharsets.UTF_8);
            } else {
                out.print(result.text().replace("\n", System.lineSeparator()));
            }
            return result.exitCode();
        } catch (IOException e) {
            err.println("Cannot read or write file: " + e);
            return 2;
        }
    }

    private static void select(Options options, Set<Section> sections, String option, Section section) {
        if (options.isSet(option)) {
            sections.add(section);
        }
    }

    private int usageError(PrintStream err, String message) {
        err.println(message);
        err.println("Run with --help to see usage.");
        return 2;
    }
}
