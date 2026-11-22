package com.github.rnapoles.jgoldie.grmc.lalr;

import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.TreeMap;

/**
 * Finds, for each LALR state, the fewest terminals the parser must read to get into it.
 *
 * <p>The parser's states form a graph whose edges are labelled with the grammar symbol that is shifted or gone to. A
 * terminal costs one input token; a non-terminal costs as many tokens as the shortest string it can derive. Dijkstra's
 * algorithm from the start state then gives the cheapest way into every state, and replacing each non-terminal on the
 * cheapest path by its shortest derivation gives the input.
 */
public final class ShortestInputs {
    private static final int UNREACHABLE = Integer.MAX_VALUE;

    private final LalrAnalysis analysis;
    private final Map<Integer, List<Integer>> shortestDerivations = new HashMap<>();
    private final int[] distance;
    private final int[] previousState;
    private final int[] previousSymbol;

    public ShortestInputs(LalrAnalysis analysis) {
        this.analysis = analysis;
        int count = analysis.states().size();
        this.distance = new int[count];
        this.previousState = new int[count];
        this.previousSymbol = new int[count];
        computeShortestDerivations();
        computeShortestPaths();
    }

    /**
     * The shortest list of terminals (symbol ids) after which the parser, given a suitable lookahead, is in {@code state};
     * empty if no finite input leads there (for example because the state needs a non-terminal that derives no string).
     */
    public Optional<List<Integer>> reaching(int state) {
        if (distance[state] == UNREACHABLE) {
            return Optional.empty();
        }
        List<Integer> symbols = new ArrayList<>();
        for (int s = state; previousState[s] >= 0; s = previousState[s]) {
            symbols.add(0, previousSymbol[s]);
        }
        List<Integer> terminals = new ArrayList<>();
        symbols.forEach(symbol -> terminals.addAll(shortestDerivations.get(symbol)));
        return Optional.of(terminals);
    }

    /** The shortest list of terminals (symbol ids) the symbol derives, or null if it derives no string. */
    public List<Integer> derivation(int symbol) {
        return shortestDerivations.get(symbol);
    }

    private void computeShortestDerivations() {
        for (Symbol symbol : analysis.symbols()) {
            if (symbol.type() != SymbolType.NON_TERMINAL) {
                shortestDerivations.put(symbol.id(), List.of(symbol.id()));
            }
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int ruleId = 0; ruleId < analysis.startRuleId(); ruleId++) {
                Rule rule = analysis.rules().get(ruleId);
                List<Integer> derivation = new ArrayList<>();
                boolean derivable = true;
                for (int symbol : rule.subSymbolIndices()) {
                    List<Integer> part = shortestDerivations.get(symbol);
                    if (part == null) {
                        derivable = false;
                        break;
                    }
                    derivation.addAll(part);
                }
                List<Integer> known = shortestDerivations.get(rule.symbolIndex());
                if (derivable && (known == null || derivation.size() < known.size())) {
                    shortestDerivations.put(rule.symbolIndex(), derivation);
                    changed = true;
                }
            }
        }
    }

    private void computeShortestPaths() {
        Arrays.fill(distance, UNREACHABLE);
        Arrays.fill(previousState, -1);
        Arrays.fill(previousSymbol, -1);

        PriorityQueue<int[]> queue = new PriorityQueue<>(Comparator.<int[]>comparingInt(e -> e[0]).thenComparingInt(e -> e[1]));
        distance[0] = 0;
        queue.add(new int[] {0, 0});
        while (!queue.isEmpty()) {
            int[] entry = queue.poll();
            int state = entry[1];
            if (entry[0] > distance[state]) {
                continue;
            }
            for (Map.Entry<Integer, Integer> transition : new TreeMap<>(analysis.states().get(state).transitions()).entrySet()) {
                List<Integer> derivation = shortestDerivations.get(transition.getKey());
                if (derivation == null) {
                    continue;
                }
                int target = transition.getValue();
                int cost = distance[state] + derivation.size();
                if (cost < distance[target]) {
                    distance[target] = cost;
                    previousState[target] = state;
                    previousSymbol[target] = transition.getKey();
                    queue.add(new int[] {cost, target});
                }
            }
        }
    }
}
