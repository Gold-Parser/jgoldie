package com.semitwist.goldie.grmc;

import java.util.function.Consumer;

/**
 * Settings for {@link GrammarCompiler}.
 *
 * @param goldCompatibility number symbols and order table entries the way GOLD does
 * @param keepDebugInfo     also produce Graphviz DOT descriptions of the lexer's NFA and DFA
 * @param minimizeDfa       merge lexer DFA states that cannot be told apart (the lexer behaves identically, with a smaller table)
 * @param progress          receives a line per compilation step with its duration (may be null)
 */
public record CompilerOptions(boolean goldCompatibility, boolean keepDebugInfo, boolean minimizeDfa, Consumer<String> progress) {

    public static CompilerOptions defaults() {
        return new CompilerOptions(false, false, false, null);
    }

    public CompilerOptions withGoldCompatibility(boolean value) {
        return new CompilerOptions(value, keepDebugInfo, minimizeDfa, progress);
    }

    public CompilerOptions withDebugInfo(boolean value) {
        return new CompilerOptions(goldCompatibility, value, minimizeDfa, progress);
    }

    public CompilerOptions withMinimizedDfa(boolean value) {
        return new CompilerOptions(goldCompatibility, keepDebugInfo, value, progress);
    }

    public CompilerOptions withProgress(Consumer<String> listener) {
        return new CompilerOptions(goldCompatibility, keepDebugInfo, minimizeDfa, listener);
    }
}
