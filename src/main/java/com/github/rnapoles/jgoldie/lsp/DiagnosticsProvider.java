package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.diagnostic.Diagnostic.Suggestion;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.grmc.lalr.LalrAnalysis;
import com.github.rnapoles.jgoldie.lint.FindingLocator;
import com.github.rnapoles.jgoldie.lint.GrammarLinter;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Check;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Finding;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.token.SourceSpan;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Compiles a grammar and turns what the compiler reports (syntax errors, undefined symbols, warnings) and, when it
 * compiled, what the linter finds (unused terminals, unreachable or non-productive rules, left recursion, rules never
 * reduced) into LSP diagnostics. Goldie's diagnostics already carry UTF-16 offsets, which are what LSP positions count.
 *
 * <p><b>Decisions:</b> lint findings are warnings like in {@code goldie lint}, with the {@code Unnecessary} tag for
 * unused and unreachable definitions so editors fade them, and without the left recursion check unless asked for; they are only reported for a grammar that compiles, because
 * the linter works on the compiled tables. Each diagnostic has a {@code code} (the kind), and {@code data} that the
 * quick fixes use: {@code data.fix} for a suggestion of the compiler ({@code title}, {@code range}, {@code newText}) and
 * {@code data.symbol} for a lint finding.
 */
public final class DiagnosticsProvider {
    private static final int ERROR = 1;
    private static final int WARNING = 2;
    private static final int UNNECESSARY_TAG = 1;

    /** Which lint checks to run; none if {@code checks} is empty. */
    public record LintOptions(Set<Check> checks) {
        public LintOptions {
            checks = checks.isEmpty() ? EnumSet.noneOf(Check.class) : EnumSet.copyOf(checks);
        }

        public static LintOptions all() {
            return new LintOptions(EnumSet.allOf(Check.class));
        }

        /**
         * Every check except left recursion: direct left recursion is the normal way to write a list or an
         * expression for an LALR parser, so reporting it on every such rule would drown the useful findings.
         */
        public static LintOptions defaults() {
            Set<Check> checks = EnumSet.allOf(Check.class);
            checks.remove(Check.LEFT_RECURSION);
            return new LintOptions(checks);
        }

        public static LintOptions none() {
            return new LintOptions(Set.of());
        }
    }

    /** The diagnostics, and the compiled language if the grammar compiled (null otherwise). */
    public record Analysis(List<Map<String, Object>> diagnostics, Language language) {}

    private final LintOptions lint;

    public DiagnosticsProvider() {
        this(LintOptions.defaults());
    }

    public DiagnosticsProvider(LintOptions lint) {
        this.lint = lint;
    }

    public List<Map<String, Object>> diagnose(String text, String name) {
        return analyse(text, name).diagnostics();
    }

    public Analysis analyse(String text, String name) {
        Positions positions = new Positions(text);
        List<Diagnostic> reports;
        Language language = null;
        LalrAnalysis analysis = null;
        try {
            CompilationResult result = new GrammarCompiler().compile(text, name);
            reports = result.diagnostics().reports();
            language = result.language();
            analysis = result.analysis().orElse(null);
        } catch (GrammarCompileException e) {
            reports = e.reports();
        } catch (GoldieException | IllegalStateException | StackOverflowError e) {
            return new Analysis(List.of(diagnostic(positions, text, 0, 0, ERROR, "internal", String.valueOf(e.getMessage()))),
                    null);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        boolean explainConflicts = language != null && lint.checks().contains(Check.CONFLICT);
        for (Diagnostic d : reports) {
            if (explainConflicts && isConflictWarning(d)) {
                continue; // replaced by the shorter explanation of the CONFLICT lint check
            }
            Map<String, Object> lsp = diagnostic(positions, text, d.span().offset(), d.span().endOffset(),
                    d.isError() ? ERROR : WARNING, d.kind().code(), d.message());
            if (d.suggestion() != null) {
                lsp.put("data", Json.obj("fix", fix(positions, d.suggestion())));
            }
            result.add(lsp);
        }
        if (language != null && !lint.checks().isEmpty()) {
            result.addAll(lintDiagnostics(text, name, positions, language, analysis));
        }
        return new Analysis(result, language);
    }

    private List<Map<String, Object>> lintDiagnostics(String text, String name, Positions positions, Language language,
                                                           LalrAnalysis analysis) {
        FindingLocator locator = new FindingLocator(text, name);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Finding f : GrammarLinter.lint(language, lint.checks(), analysis)) {
            SourceSpan span = locator.locate(f);
            Map<String, Object> d = diagnostic(positions, text, span.offset(), span.endOffset(),
                    f.severity() == Diagnostic.Severity.ERROR ? ERROR : WARNING, f.check().kind().code(), f.message());
            if (f.check() == Check.UNUSED_TERMINAL || f.check() == Check.UNREACHABLE) {
                d.put("tags", List.of(UNNECESSARY_TAG));
            }
            if (f.symbol() != null) {
                d.put("data", Json.obj("symbol", f.symbol()));
            }
            result.add(d);
        }
        return result;
    }

    private static boolean isConflictWarning(Diagnostic d) {
        return d.message().startsWith("Shift-Reduce conflict") || d.message().startsWith("Reduce-Reduce conflict");
    }

    /** The suggestion as a text edit with a title, in the form quick fixes read from {@code data.fix}. */
    private static Map<String, Object> fix(Positions positions, Suggestion s) {
        SourceSpan at = s.at();
        return switch (s.action()) {
            case INSERT -> Json.obj("title", s.describe(), "range", positions.range(at.offset(), at.offset()),
                    "newText", s.text());
            case DELETE -> Json.obj("title", s.describe(), "range", positions.range(at.offset(), at.endOffset()),
                    "newText", "");
        };
    }

    private static Map<String, Object> diagnostic(Positions positions, String text, int start, int end, int severity,
                                                  String code, String message) {
        int from = start;
        int to = end;
        if (to <= from) { // an empty range would show no squiggle: widen it to the neighbouring character
            if (from < text.length()) {
                to = from + 1;
            } else if (from > 0) {
                from = from - 1;
                to = start;
            }
        }
        return Json.obj("range", positions.range(from, to), "severity", severity, "code", code,
                "source", "goldie", "message", message);
    }
}
