package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.diagnostic.JsonDiagnosticRenderer;
import com.github.rnapoles.jgoldie.diagnostic.RichDiagnosticRenderer;
import com.github.rnapoles.jgoldie.diagnostic.TextDiagnosticRenderer;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.io.SourceReader;
import com.github.rnapoles.jgoldie.lexer.LineIndex;
import com.github.rnapoles.jgoldie.lint.GrammarLinter;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Check;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Finding;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.token.SourceSpan;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Looks for likely mistakes in a grammar: unused terminals, unreachable or non-productive rules, left recursion. */
public final class LintCommand implements Command {

    private static final String HELP = """
            Look for likely mistakes in a grammar (a .grm file, or a compiled .cgt file).

            Usage: goldie lint [options] <grammar.grm | language.cgt>

            Checks:
              unused-terminal   a terminal that no rule uses
              unreachable       a non-terminal that cannot be reached from the start symbol
              non-productive    a non-terminal that derives no sentence (recursion without a base case)
              left-recursion    a non-terminal that can derive itself as its own first symbol, directly or
                                through other non-terminals (direct left recursion is normal for LALR)
              never-reduced     a rule the parser table never reduces (usually hidden by a conflict)

            Options:
              --skip <checks>       Do not run these checks (comma separated, for example left-recursion)
              --text-diagnostics    One plain line per finding: file(line:column): message
              --json-diagnostics    All findings as one JSON document on stdout
              -h, --help, /?        Displays this help screen

            Findings are shown like compiler messages, with the line of the grammar, when the input is a .grm
            file; for a .cgt (which has no source text) they are plain lines.

            Exit code: 0 = nothing found, 1 = findings, 2 = usage error, unreadable file or a grammar that does
            not compile.
            """;

    @Override public String name() { return "lint"; }
    @Override public String summary() { return "Warn about unused terminals, unreachable rules, left recursion ..."; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty()) {
            out.print(HELP);
            return 0;
        }
        Options options;
        try {
            options = new Options().flag("help", "-h").value("skip", null)
                    .flag("text-diagnostics", null).flag("json-diagnostics", null).parse(args);
        } catch (Options.UsageException e) {
            return usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            out.print(HELP);
            return 0;
        }
        if (options.positionals().size() != 1) {
            return usageError(err, options.positionals().isEmpty()
                    ? "Must specify a grammar or CGT file." : "Can only specify one input file.");
        }
        if (options.isSet("text-diagnostics") && options.isSet("json-diagnostics")) {
            return usageError(err, "Choose one of --text-diagnostics and --json-diagnostics.");
        }
        Set<Check> checks = EnumSet.allOf(Check.class);
        if (options.isSet("skip")) {
            try {
                for (String code : options.get("skip", "").split(",")) {
                    if (!code.isBlank()) {
                        checks.remove(Check.fromCode(code));
                    }
                }
            } catch (IllegalArgumentException e) {
                return usageError(err, e.getMessage() + ". Checks: " + String.join(", ",
                        java.util.Arrays.stream(Check.values()).map(Check::code).toList()));
            }
        }
        boolean json = options.isSet("json-diagnostics");
        boolean text = options.isSet("text-diagnostics");

        Path input = Path.of(options.positionals().get(0));
        String name = input.toString();
        boolean grammar = name.toLowerCase(Locale.ROOT).endsWith(".grm");
        try {
            String source = null;
            Language language;
            if (grammar) {
                source = SourceReader.readFile(input);
                try {
                    language = new GrammarCompiler().compile(source, name).language();
                } catch (GrammarCompileException e) {
                    PrintStream target = json ? out : err;
                    target.print(json ? new JsonDiagnosticRenderer().render(e.reports())
                            : text ? new TextDiagnosticRenderer().render(e.reports())
                            : new RichDiagnosticRenderer(source).withoutSummary().render(e.reports()));
                    if (!json) {
                        err.println("The grammar does not compile, so it cannot be checked.");
                    }
                    return 2;
                }
            } else {
                language = new CgtLanguageLoader().load(input);
            }

            List<Finding> findings = GrammarLinter.lint(language, checks);
            Locator locator = source == null ? null : new Locator(source, name);
            List<Diagnostic> diagnostics = new ArrayList<>();
            for (Finding f : findings) {
                SourceSpan span = locator == null ? SourceSpan.unknown() : locator.locate(f);
                diagnostics.add(new Diagnostic(f.severity(), f.check().kind(), f.message(), span, "", List.of(), null));
            }
            diagnostics.sort(Comparator.comparingInt((Diagnostic d) -> d.span().offset()));

            if (json) {
                out.print(new JsonDiagnosticRenderer().render(diagnostics));
            } else if (diagnostics.isEmpty()) {
                out.println("No problems found in " + name);
            } else if (locator == null) {
                for (Diagnostic d : diagnostics) {
                    out.println("%s: %s[%s]: %s".formatted(name, d.severity().label(), d.kind().code(), d.message()));
                }
            } else {
                out.print(text ? new TextDiagnosticRenderer().render(diagnostics)
                        : new RichDiagnosticRenderer(source).withoutSummary().render(diagnostics));
            }
            if (!json && !diagnostics.isEmpty()) {
                long errors = diagnostics.stream().filter(Diagnostic::isError).count();
                out.println("%d finding(s): %d error(s), %d warning(s)".formatted(diagnostics.size(), errors,
                        diagnostics.size() - errors));
            }
            return diagnostics.isEmpty() ? 0 : 1;
        } catch (GoldieException e) {
            err.println("Cannot check the grammar: " + e.getMessage());
            return 2;
        }
    }

    /** Finds where in the grammar's text a finding's symbol is defined. */
    private static final class Locator {
        private final String source;
        private final String file;
        private final LineIndex lines;

        Locator(String source, String file) {
            this.source = source;
            this.file = file;
            this.lines = new LineIndex(source);
        }

        SourceSpan locate(Finding f) {
            if (f.symbol() == null) {
                return top();
            }
            String name = f.symbol();
            Pattern pattern;
            if (name.startsWith("<")) {
                pattern = Pattern.compile("(?im)^[ \\t]*(" + Pattern.quote(name) + ")[ \\t]*::=");
            } else {
                pattern = Pattern.compile("(?m)^[ \\t]*(" + Pattern.quote(name) + ")[ \\t]*=");
            }
            Matcher m = pattern.matcher(source);
            if (m.find()) {
                return span(m.start(1), m.end(1));
            }
            // a virtual terminal is named inside the "Virtual Terminals" parameter
            Matcher virtual = Pattern.compile("(?im)^[ \\t]*\"Virtual Terminals\"[^\\r\\n]*").matcher(source);
            if (virtual.find()) {
                Matcher inLine = Pattern.compile("(?<![\\w.-])'?" + Pattern.quote(name) + "'?(?![\\w.-])")
                        .matcher(virtual.group());
                if (inLine.find()) {
                    return span(virtual.start() + inLine.start(), virtual.start() + inLine.end());
                }
            }
            return top();
        }

        private SourceSpan top() {
            return span(0, 0);
        }

        private SourceSpan span(int start, int end) {
            return new SourceSpan(file, lines.lineOf(start), lines.columnOf(start), start, end,
                    lines.lineOf(end), lines.columnOf(end));
        }
    }

    private int usageError(PrintStream err, String message) {
        err.println(message);
        err.println("Run with --help to see usage.");
        return 2;
    }
}
