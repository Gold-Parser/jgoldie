package com.github.rnapoles.jgoldie.grmc;

import java.util.function.Consumer;

/**
 * Settings for {@link GrammarCompiler}.
 *
 * @param goldCompatibility number symbols and order table entries the way GOLD does
 * @param keepDebugInfo     also produce Graphviz DOT descriptions of the lexer's NFA and DFA
 * @param minimizeDfa       merge lexer DFA states that cannot be told apart (the lexer behaves identically, with a smaller table)
 * @param report            also produce a report of the LALR states and an explanation of each conflict
 * @param conflictPolicy    what a shift/reduce or reduce/reduce conflict does: warn (shift wins) or fail
 * @param progress          receives a line per compilation step with its duration (may be null)
 */
public record CompilerOptions(boolean goldCompatibility, boolean keepDebugInfo, boolean minimizeDfa, boolean report,
                              ConflictPolicy conflictPolicy, Consumer<String> progress) {

    public static CompilerOptions defaults() {
        return new CompilerOptions(false, false, false, false, ConflictPolicy.SHIFT, null);
    }

    public CompilerOptions withGoldCompatibility(boolean value) {
        return new CompilerOptions(value, keepDebugInfo, minimizeDfa, report, conflictPolicy, progress);
    }

    public CompilerOptions withDebugInfo(boolean value) {
        return new CompilerOptions(goldCompatibility, value, minimizeDfa, report, conflictPolicy, progress);
    }

    public CompilerOptions withMinimizedDfa(boolean value) {
        return new CompilerOptions(goldCompatibility, keepDebugInfo, value, report, conflictPolicy, progress);
    }

    public CompilerOptions withReport(boolean value) {
        return new CompilerOptions(goldCompatibility, keepDebugInfo, minimizeDfa, value, conflictPolicy, progress);
    }

    public CompilerOptions withProgress(Consumer<String> listener) {
        return new CompilerOptions(goldCompatibility, keepDebugInfo, minimizeDfa, report, conflictPolicy, listener);
    }

    public CompilerOptions withConflictPolicy(ConflictPolicy policy) {
        return new CompilerOptions(goldCompatibility, keepDebugInfo, minimizeDfa, report, policy, progress);
    }
}
