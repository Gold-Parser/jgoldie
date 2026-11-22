package com.github.rnapoles.jgoldie.grmc.lalr;

import com.github.rnapoles.jgoldie.model.LalrState;
import java.util.List;
import java.util.Optional;

/**
 * The parser table produced for a grammar.
 *
 * @param analysis the items and conflicts behind the table; present only if the generator was asked to keep them
 */
public record LalrResult(List<LalrState> table, int initialState, Optional<LalrAnalysis> analysis) {
    public LalrResult {
        table = List.copyOf(table);
    }
}
