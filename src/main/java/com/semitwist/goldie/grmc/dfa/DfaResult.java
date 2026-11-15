package com.semitwist.goldie.grmc.dfa;

import com.semitwist.goldie.grmc.nfa.NfaState;
import com.semitwist.goldie.model.CharSet;
import com.semitwist.goldie.model.DfaState;
import java.util.List;

/** Everything produced while turning a grammar's terminals into a lexer DFA. */
public record DfaResult(
        List<DfaState> table,
        List<CharSet> charSets,
        int initialState,
        List<NfaState> nfaStates,
        List<RawDfaState> dfaStates) {

    public DfaResult {
        table = List.copyOf(table);
        charSets = List.copyOf(charSets);
        nfaStates = List.copyOf(nfaStates);
        dfaStates = List.copyOf(dfaStates);
    }
}
