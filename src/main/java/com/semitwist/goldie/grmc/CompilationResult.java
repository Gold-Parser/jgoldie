package com.semitwist.goldie.grmc;

import com.semitwist.goldie.model.Language;
import java.util.Optional;

/**
 * A successfully compiled grammar. Warnings (if any) are in {@link #diagnostics()}.
 *
 * @param nfaStateCount number of states in the lexer's NFA before conversion to a DFA
 * @param debug         DOT diagrams, present only if {@link CompilerOptions#keepDebugInfo()} was set
 */
public record CompilationResult(Language language, Diagnostics diagnostics, int nfaStateCount, Optional<DebugInfo> debug) {

    /** Graphviz DOT descriptions of the lexer automata. */
    public record DebugInfo(String nfaDot, String dfaDot) {}
}
