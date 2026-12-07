package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.ParseResult;
import com.github.rnapoles.jgoldie.ParseReport;
import com.github.rnapoles.jgoldie.diagnostic.TextDiagnosticRenderer;
import com.github.rnapoles.jgoldie.grmc.ast.GrammarAstBuilder;
import com.github.rnapoles.jgoldie.grmc.ast.GrammarModel;
import com.github.rnapoles.jgoldie.grmc.dfa.DfaGenerator;
import com.github.rnapoles.jgoldie.grmc.dfa.DfaMinimizer;
import com.github.rnapoles.jgoldie.grmc.dfa.DfaResult;
import com.github.rnapoles.jgoldie.grmc.lalr.LalrGenerator;
import com.github.rnapoles.jgoldie.grmc.lalr.LalrReportWriter;
import com.github.rnapoles.jgoldie.grmc.lalr.LalrResult;
import com.github.rnapoles.jgoldie.grmc.lalr.ReduceReduceChecker;
import com.github.rnapoles.jgoldie.io.SourceReader;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.token.Token;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Compiles a GOLD grammar definition ({@code .grm}) into a {@link Language} (what a {@code .cgt} file holds).
 *
 * <pre>{@code
 * Language language = new GrammarCompiler().compileFile(Path.of("calc.grm")).language();
 * GoldEngine engine = GoldEngine.of(language);
 * }</pre>
 *
 * <p>The stages are: parse the grammar text with the bundled GOLD meta-language; collect its definitions into
 * a {@link GrammarModel}; number symbols and rules; generate the lexer DFA; generate the LALR parser table.
 * Instances are reusable and thread-safe.
 */
public final class GrammarCompiler {
    private final CompilerOptions options;

    public GrammarCompiler() {
        this(CompilerOptions.defaults());
    }

    public GrammarCompiler(CompilerOptions options) {
        this.options = Objects.requireNonNull(options, "options");
    }

    /**
     * @throws GrammarCompileException if the grammar has syntax errors or semantic errors (warnings alone do not fail)
     */
    public CompilationResult compileFile(Path grammarFile) {
        return compile(SourceReader.readGrammarFile(grammarFile), grammarFile.toString());
    }

    public CompilationResult compile(String grammarText) {
        return compile(grammarText, "");
    }

    public CompilationResult compile(String grammarText, String filename) {
        ParseResult parsed = timed("Parsing grammar description", () -> parse(grammarText, filename));
        Token root = parsed.root();

        Diagnostics diagnostics = new Diagnostics();
        GrammarModel model = new GrammarModel();
        GrammarAstBuilder builder = new GrammarAstBuilder(GrmSyntax.engine().language(), model, diagnostics, root);
        timed("Converting grammar description to AST", () -> builder.build(root));

        SymbolTables tables = new SymbolTables();
        boolean symbolsOk = timed("Generating symbols", () ->
                tables.assignSymbols(model, options.goldCompatibility(), diagnostics, root));
        if (!symbolsOk) {
            throw failure(diagnostics);
        }
        timed("Generating rules", () -> tables.assignRules(model, options.goldCompatibility()));

        DfaResult generated = timed("Generating lexer DFA", () -> new DfaGenerator(
                model.terminals(), builder.charSetResolver(), model.caseSensitive(), model.useAnsiMapping(),
                diagnostics, root, id -> tables.symbols().get(id).name()).generate());
        DfaResult dfa = options.minimizeDfa()
                ? timed("Minimizing lexer DFA", () -> DfaMinimizer.minimize(generated))
                : generated;

        LalrResult lalr = timed("Generating LALR table", () -> new LalrGenerator(
                tables.symbols(), tables.rules(), tables.startSymbolIndex(), SymbolTables.EOF,
                tables.terminalCount(), options.goldCompatibility(), diagnostics, root,
                id -> RuleText.of(tables.symbols(), tables.rules(), id), options.report())
                .withRuleLocations(tables::ruleLocation).withConflictPolicy(options.conflictPolicy()).generate());
        timed("Checking for LALR reduce-reduce conflicts", () -> ReduceReduceChecker.check(
                lalr.table(), tables.symbols(), id -> RuleText.of(tables.symbols(), tables.rules(), id),
                diagnostics, root, lalr.analysis().orElse(null), tables::ruleLocation, options.conflictPolicy()));

        if (diagnostics.hasErrors()) {
            throw failure(diagnostics);
        }
        Language language = assemble(model, tables, dfa, lalr, filename);
        Optional<CompilationResult.DebugInfo> debug = options.keepDebugInfo()
                ? Optional.of(new CompilationResult.DebugInfo(
                        DotWriter.nfa(dfa.nfaStates()), DotWriter.dfa(dfa.table(), dfa.charSets(), id -> tables.symbols().get(id).name(), language.initialDfaState())))
                : Optional.empty();
        Optional<String> report = options.report()
                ? Optional.of(LalrReportWriter.write(language, lalr.analysis().orElseThrow()))
                : Optional.empty();
        return new CompilationResult(language, diagnostics, dfa.nfaStates().size(), generated.table().size(), report,
                lalr.analysis(), debug);
    }

    /** Parses the grammar text; all syntax errors in it are collected, not only the first. */
    private static ParseResult parse(String grammarText, String filename) {
        // GOLD accepts a grammar whose last line has no line terminator; the meta-grammar needs one.
        if (!grammarText.isEmpty() && grammarText.charAt(grammarText.length() - 1) != '\n'
                && grammarText.charAt(grammarText.length() - 1) != '\r') {
            grammarText = grammarText + "\n";
        }
        ParseReport report = GrmSyntax.engine().check(grammarText, filename);
        if (!report.succeeded()) {
            var renderer = new TextDiagnosticRenderer();
            String message = renderer.render(report.diagnostics()) + report.errorCount() + " Error(s)";
            throw new GrammarCompileException(message, report.diagnostics(), true);
        }
        return new ParseResult(report.lexResult(), report.tree());
    }

    private static GrammarCompileException failure(Diagnostics diagnostics) {
        return new GrammarCompileException(diagnostics.summary(), diagnostics.all());
    }

    private static Language assemble(GrammarModel model, SymbolTables tables, DfaResult dfa, LalrResult lalr,
                                     String filename) {
        Language.Builder builder = new Language.Builder()
                .caseSensitive(model.caseSensitive())
                .filename(filename)
                .symbols(tables.symbols())
                .charSets(dfa.charSets())
                .rules(tables.rules())
                .dfaStates(dfa.table())
                .lalrStates(lalr.table())
                .startSymbolIndex(tables.startSymbolIndex())
                .initialDfaState(dfa.initialState())
                .initialLalrState(lalr.initialState())
                .eofSymbolIndex(SymbolTables.EOF)
                .errorSymbolIndex(SymbolTables.ERROR);
        if (model.name() != null) {
            builder.name(model.name());
        }
        if (model.version() != null) {
            builder.version(model.version());
        }
        if (model.author() != null) {
            builder.author(model.author());
        }
        if (model.about() != null) {
            builder.about(model.about());
        }
        return builder.build();
    }

    // ---- progress reporting --------------------------------------------------------------------

    private <T> T timed(String step, Supplier<T> work) {
        Consumer<String> progress = options.progress();
        if (progress == null) {
            return work.get();
        }
        long start = System.nanoTime();
        T result = work.get();
        progress.accept("%s...done (%dms)".formatted(step, (System.nanoTime() - start) / 1_000_000));
        return result;
    }

    private void timed(String step, Runnable work) {
        timed(step, () -> {
            work.run();
            return null;
        });
    }
}
