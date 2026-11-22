package com.github.rnapoles.jgoldie.grmc.dfa;

import com.github.rnapoles.jgoldie.grmc.nfa.NfaState;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaState;
import java.util.List;

/** Everything produced while turning a grammar's terminals into a lexer DFA. */
public record DfaResult(
        List<DfaState> table,
        List<CharSet> charSets,
        int initialState,
        List<NfaState> nfaStates) {

    public DfaResult {
        table = List.copyOf(table);
        charSets = List.copyOf(charSets);
        nfaStates = List.copyOf(nfaStates);
    }
}
