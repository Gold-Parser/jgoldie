package com.semitwist.goldie.grmc.lalr;

import com.semitwist.goldie.model.LalrState;
import java.util.List;

/** The parser table produced for a grammar. */
public record LalrResult(List<LalrState> table, int initialState) {
    public LalrResult {
        table = List.copyOf(table);
    }
}
