package com.github.rnapoles.jgoldie.grmc.lalr;

import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import java.util.List;
import java.util.Map;

/**
 * What the LALR generator knew while it built a parse table: the item set and lookaheads of every state and the
 * shift/reduce conflicts it resolved. The symbol and rule lists are those the generator worked with, so they end
 * with the augmented start symbol {@code <S'>} and the rule {@code <S'> ::= Start EOF}.
 *
 * @param startRuleId the augmented rule, which is the last one
 */
public record LalrAnalysis(
        List<Symbol> symbols,
        List<Rule> rules,
        int startRuleId,
        List<StateInfo> states,
        List<ShiftReduceConflict> shiftReduceConflicts) {

    public LalrAnalysis {
        symbols = List.copyOf(symbols);
        rules = List.copyOf(rules);
        states = List.copyOf(states);
        shiftReduceConflicts = List.copyOf(shiftReduceConflicts);
    }

    /**
     * An LR(0) item: a rule with a position in it.
     *
     * @param marker     how many of the rule's symbols have been seen
     * @param kernel     whether the item is part of the state's kernel (as opposed to added by closure)
     * @param lookaheads the terminals (symbol ids) that may follow the item's rule; only meaningful for items whose
     *                   marker is at the end, which are the ones the parser reduces by
     */
    public record Item(int ruleId, int marker, boolean kernel, List<Integer> lookaheads) {
        public Item {
            lookaheads = List.copyOf(lookaheads);
        }
    }

    /**
     * @param items       the kernel items first, then the closure items
     * @param transitions symbol id to the state reached by shifting or going to it, ordered by symbol id
     */
    public record StateInfo(int id, List<Item> items, Map<Integer, Integer> transitions) {
        public StateInfo {
            items = List.copyOf(items);
            transitions = Map.copyOf(transitions);
        }
    }

    /**
     * A terminal on which the state could both shift and reduce. The shift was chosen.
     *
     * @param reduceRules the rules whose reduction on that terminal was dropped
     */
    public record ShiftReduceConflict(int state, int terminal, List<Integer> reduceRules) {
        public ShiftReduceConflict {
            reduceRules = List.copyOf(reduceRules);
        }
    }
}
