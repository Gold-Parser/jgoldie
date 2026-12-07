package com.github.rnapoles.jgoldie.grmc.lalr;

import com.github.rnapoles.jgoldie.grmc.ConflictPolicy;
import com.github.rnapoles.jgoldie.grmc.Diagnostics;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.LalrState;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.IntFunction;

/**
 * Finds where one lookahead leads to more than one reduction, and warns about it. (Shift/reduce conflicts were already
 * resolved while the lookaheads were derived.)
 */
public final class ReduceReduceChecker {

    /**
     * Several reductions are possible in one state.
     *
     * @param symbols the lookahead terminals (symbol ids) on which more than one rule could be reduced
     * @param rules   the rules involved, in the order they were found
     */
    public record Conflict(int state, List<Integer> symbols, List<Integer> rules) {
        public Conflict {
            symbols = List.copyOf(symbols);
            rules = List.copyOf(rules);
        }
    }

    private ReduceReduceChecker() {}

    /** Every reduce/reduce conflict of the table, by state. */
    public static List<Conflict> find(List<LalrState> table) {
        List<Conflict> conflicts = new ArrayList<>();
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
            if (!conflictingSymbols.isEmpty()) {
                conflicts.add(new Conflict(stateId, conflictingSymbols, conflictingRules));
            }
        }
        return conflicts;
    }

    public static void check(List<LalrState> table, List<Symbol> symbols, IntFunction<String> ruleText,
                             Diagnostics diagnostics, Token location, LalrAnalysis analysis) {
        check(table, symbols, ruleText, diagnostics, location, analysis, id -> null);
    }

    public static void check(List<LalrState> table, List<Symbol> symbols, IntFunction<String> ruleText,
                             Diagnostics diagnostics, Token location, LalrAnalysis analysis,
                             IntFunction<Token> ruleLocation) {
        check(table, symbols, ruleText, diagnostics, location, analysis, ruleLocation, ConflictPolicy.SHIFT);
    }

    public static void check(List<LalrState> table, List<Symbol> symbols, IntFunction<String> ruleText,
                             Diagnostics diagnostics, Token location, LalrAnalysis analysis,
                             IntFunction<Token> ruleLocation, ConflictPolicy policy) {
        ConflictExplainer explainer = analysis == null ? null : new ConflictExplainer(analysis);
        for (Conflict conflict : find(table)) {
            StringBuilder lookaheads = new StringBuilder();
            conflict.symbols().forEach(id -> lookaheads.append(' ').append(symbols.get(id).name()));
            StringBuilder rules = new StringBuilder();
            conflict.rules().forEach(id -> rules.append("\n    ").append(ruleText.apply(id)));

            Token at = conflict.rules().isEmpty() ? null : ruleLocation.apply(conflict.rules().get(0));
            String message = ("Reduce-Reduce conflict:\n"
                            + "  In LALR State #%s\n"
                            + "  When next token is one of:%s\n"
                            + "  Don't know which rule to reduce:%s\n%s")
                            .formatted(conflict.state(), lookaheads, rules, explainer == null ? ""
                                    : explainer.reduceReduce(conflict.state(), conflict.symbols().get(0)));
            if (policy == ConflictPolicy.STRICT) {
                diagnostics.error(at != null ? at : location, message);
            } else {
                diagnostics.warning(at != null ? at : location, message);
            }
        }
    }
}
