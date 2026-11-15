package com.semitwist.goldie.grmc;

import java.util.function.Consumer;

/**
 * Settings for {@link GrammarCompiler}.
 *
 * @param goldCompatibility number symbols and order table entries the way GOLD does
 * @param keepDebugInfo     also produce Graphviz DOT descriptions of the lexer's NFA and DFA
 * @param progress          receives a line per compilation step with its duration (may be null)
 */
public record CompilerOptions(boolean goldCompatibility, boolean keepDebugInfo, Consumer<String> progress) {

    public static CompilerOptions defaults() {
        return new CompilerOptions(false, false, null);
    }

    public CompilerOptions withGoldCompatibility(boolean value) {
        return new CompilerOptions(value, keepDebugInfo, progress);
    }

    public CompilerOptions withDebugInfo(boolean value) {
        return new CompilerOptions(goldCompatibility, value, progress);
    }

    public CompilerOptions withProgress(Consumer<String> listener) {
        return new CompilerOptions(goldCompatibility, keepDebugInfo, listener);
    }
}
