package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.grmc.lalr.LalrAnalysis;
import com.github.rnapoles.jgoldie.model.Language;
import java.util.Optional;

/**
 * A successfully compiled grammar. Warnings (if any) are in {@link #diagnostics()}.
 *
 * @param nfaStateCount number of states in the lexer's NFA before conversion to a DFA
 * @param unminimizedDfaStateCount number of DFA states as generated; equal to the language's own count unless the DFA was minimized
 * @param report        the LALR report ({@link CompilerOptions#report()}), if it was asked for
 * @param analysis      the LALR items and conflicts behind the table, always kept so that conflicts can be explained
 * @param debug         DOT diagrams, present only if {@link CompilerOptions#keepDebugInfo()} was set
 */
public record CompilationResult(Language language, Diagnostics diagnostics, int nfaStateCount,
                                int unminimizedDfaStateCount, Optional<String> report, Optional<LalrAnalysis> analysis, Optional<DebugInfo> debug) {

    /** Graphviz DOT descriptions of the lexer automata. */
    public record DebugInfo(String nfaDot, String dfaDot) {}
}
