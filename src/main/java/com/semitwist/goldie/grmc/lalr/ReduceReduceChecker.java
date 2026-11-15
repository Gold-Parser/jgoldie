package com.semitwist.goldie.grmc.lalr;

import com.semitwist.goldie.grmc.Diagnostics;
import com.semitwist.goldie.model.LalrAction;
import com.semitwist.goldie.model.LalrActionType;
import com.semitwist.goldie.model.LalrState;
import com.semitwist.goldie.model.Symbol;
import com.semitwist.goldie.token.Token;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.IntFunction;

/**
 * Warns where one lookahead leads to more than one reduction. (Shift/reduce conflicts were already resolved
 * while the lookaheads were derived.)
 */
public final class ReduceReduceChecker {

    private ReduceReduceChecker() {}

    public static void check(List<LalrState> table, List<Symbol> symbols, IntFunction<String> ruleText,
                             Diagnostics diagnostics, Token location) {
        for (int stateId = 0; stateId < table.size(); stateId++) {
            TreeMap<Integer, List<Integer>> reduceRulesBySymbol = new TreeMap<>();
            for (LalrAction action : table.get(stateId).actions()) {
                if (action.type() == LalrActionType.REDUCE) {
                    reduceRulesBySymbol.computeIfAbsent(action.symbolId(), k -> new ArrayList<>()).add(action.target());
                }
            }
            List<Integer> conflictingSymbols = new ArrayList<>();
            List<Integer> conflictingRules = new ArrayList<>();
            reduceRulesBySymbol.forEach((symbolId, ruleIds) -> {
                if (ruleIds.size() > 1) {
                    conflictingSymbols.add(symbolId);
                    ruleIds.stream().filter(r -> !conflictingRules.contains(r)).forEach(conflictingRules::add);
                }
            });
            if (conflictingSymbols.isEmpty()) {
                continue;
            }
            StringBuilder lookaheads = new StringBuilder();
            conflictingSymbols.forEach(id -> lookaheads.append(' ').append(symbols.get(id).name()));
            StringBuilder rules = new StringBuilder();
            conflictingRules.forEach(id -> rules.append("\n    ").append(ruleText.apply(id)));

            diagnostics.warning(location,
                    ("Reduce-Reduce conflict:\n"
                            + "  In LALR State #%s\n"
                            + "  When next token is one of:%s\n"
                            + "  Don't know which rule to reduce:%s\n")
                            .formatted(stateId, lookaheads, rules));
        }
    }
}
