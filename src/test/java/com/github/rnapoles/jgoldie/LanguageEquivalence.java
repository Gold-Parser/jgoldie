package com.github.rnapoles.jgoldie;

import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.Language;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Decides whether two compiled languages behave identically, regardless of how their states and symbols
 * happen to be numbered or whether one DFA is a more minimal form of the other.
 *
 * <p>Both checks explore the two automata in lockstep from their start states. Whenever the pair of states
 * reached disagrees about what happens next, the languages differ and a description is returned.
 */
final class LanguageEquivalence {

    private LanguageEquivalence() {}

    /** @return a description of the first difference found, or empty if the languages are equivalent */
    static Optional<String> difference(Language a, Language b) {
        Optional<String> symbols = compareSymbolNames(a, b);
        if (symbols.isPresent()) {
            return symbols;
        }
        Optional<String> dfa = compareDfa(a, b);
        if (dfa.isPresent()) {
            return dfa.map(s -> "DFA: " + s);
        }
        return compareLalr(a, b).map(s -> "LALR: " + s);
    }

    private static Optional<String> compareSymbolNames(Language a, Language b) {
        Set<String> namesA = new TreeSet<>();
        Set<String> namesB = new TreeSet<>();
        a.symbols().forEach(s -> namesA.add(s.type() + ":" + s.name()));
        b.symbols().forEach(s -> namesB.add(s.type() + ":" + s.name()));
        if (!namesA.equals(namesB)) {
            Set<String> onlyA = new TreeSet<>(namesA);
            onlyA.removeAll(namesB);
            Set<String> onlyB = new TreeSet<>(namesB);
            onlyB.removeAll(namesA);
            return Optional.of("symbol sets differ; only in first: " + onlyA + ", only in second: " + onlyB);
        }
        if (!a.startSymbol().name().equals(b.startSymbol().name())) {
            return Optional.of("start symbols differ: " + a.startSymbol().name() + " vs " + b.startSymbol().name());
        }
        if (a.caseSensitive() != b.caseSensitive()) {
            return Optional.of("case sensitivity differs");
        }
        return Optional.empty();
    }

    // ---- DFA ---------------------------------------------------------------------------------------

    private record Pair(int a, int b) {}

    private record Segment(int start, int end, int target) {}

    /** The state's transitions as sorted, non-overlapping segments of code points. */
    private static List<Segment> segments(Language lang, DfaState state) {
        List<Segment> segments = new ArrayList<>();
        for (DfaEdge edge : state.edges()) {
            for (CharSet.Range range : lang.charSet(edge.charSetIndex()).ranges()) {
                segments.add(new Segment(range.start(), range.end(), edge.targetStateIndex()));
            }
        }
        segments.sort((x, y) -> Integer.compare(x.start(), y.start()));
        return segments;
    }

    private static String acceptName(Language lang, DfaState state) {
        return state.accept() ? lang.symbol(state.acceptSymbolIndex()).name() : null;
    }

    private static Optional<String> compareDfa(Language a, Language b) {
        Deque<Pair> todo = new ArrayDeque<>();
        Set<Pair> seen = new HashSet<>();
        Pair start = new Pair(a.initialDfaState(), b.initialDfaState());
        todo.add(start);
        seen.add(start);

        while (!todo.isEmpty()) {
            Pair pair = todo.poll();
            DfaState stateA = a.dfaState(pair.a());
            DfaState stateB = b.dfaState(pair.b());

            String acceptA = acceptName(a, stateA);
            String acceptB = acceptName(b, stateB);
            if (acceptA == null ? acceptB != null : !acceptA.equals(acceptB)) {
                return Optional.of("states (%d,%d) accept different symbols: %s vs %s"
                        .formatted(pair.a(), pair.b(), acceptA, acceptB));
            }

            List<Segment> segsA = segments(a, stateA);
            List<Segment> segsB = segments(b, stateB);
            // Compare over every boundary where either state's behaviour can change.
            TreeSet<Integer> boundaries = new TreeSet<>();
            for (Segment s : segsA) {
                boundaries.add(s.start());
                boundaries.add(s.end() + 1);
            }
            for (Segment s : segsB) {
                boundaries.add(s.start());
                boundaries.add(s.end() + 1);
            }
            for (int boundary : boundaries) {
                int targetA = targetAt(segsA, boundary);
                int targetB = targetAt(segsB, boundary);
                if ((targetA < 0) != (targetB < 0)) {
                    return Optional.of("states (%d,%d) disagree on whether U+%04X is accepted (%d vs %d)"
                            .formatted(pair.a(), pair.b(), boundary, targetA, targetB));
                }
                if (targetA >= 0) {
                    Pair next = new Pair(targetA, targetB);
                    if (seen.add(next)) {
                        todo.add(next);
                    }
                }
            }
        }
        return Optional.empty();
    }

    /** The target state for code point {@code cp}, or -1 if no segment contains it. */
    private static int targetAt(List<Segment> segments, int cp) {
        for (Segment s : segments) {
            if (cp >= s.start() && cp <= s.end()) {
                return s.target();
            }
            if (s.start() > cp) {
                break;
            }
        }
        return -1;
    }

    // ---- LALR --------------------------------------------------------------------------------------

    private static Map<String, LalrAction> actionsByKey(Language lang, int stateIndex) {
        Map<String, LalrAction> actions = new TreeMap<>();
        for (LalrAction action : lang.lalrState(stateIndex).actions()) {
            String key = lang.symbol(action.symbolId()).name() + " " + action.type();
            actions.putIfAbsent(key, action);
        }
        return actions;
    }

    private static Optional<String> compareLalr(Language a, Language b) {
        Deque<Pair> todo = new ArrayDeque<>();
        Set<Pair> seen = new HashSet<>();
        Pair start = new Pair(a.initialLalrState(), b.initialLalrState());
        todo.add(start);
        seen.add(start);

        while (!todo.isEmpty()) {
            Pair pair = todo.poll();
            Map<String, LalrAction> actionsA = actionsByKey(a, pair.a());
            Map<String, LalrAction> actionsB = actionsByKey(b, pair.b());
            if (!actionsA.keySet().equals(actionsB.keySet())) {
                Set<String> onlyA = new TreeSet<>(actionsA.keySet());
                onlyA.removeAll(actionsB.keySet());
                Set<String> onlyB = new TreeSet<>(actionsB.keySet());
                onlyB.removeAll(actionsA.keySet());
                return Optional.of("states (%d,%d) have different actions; only first: %s; only second: %s"
                        .formatted(pair.a(), pair.b(), onlyA, onlyB));
            }
            for (Map.Entry<String, LalrAction> entry : actionsA.entrySet()) {
                LalrAction actionA = entry.getValue();
                LalrAction actionB = actionsB.get(entry.getKey());
                if (actionA.type() == LalrActionType.REDUCE) {
                    if (!a.ruleToString(actionA.target()).equals(b.ruleToString(actionB.target()))) {
                        return Optional.of("states (%d,%d) on %s reduce different rules: %s vs %s".formatted(
                                pair.a(), pair.b(), entry.getKey(),
                                a.ruleToString(actionA.target()), b.ruleToString(actionB.target())));
                    }
                } else if (actionA.type() == LalrActionType.SHIFT || actionA.type() == LalrActionType.GOTO) {
                    Pair next = new Pair(actionA.target(), actionB.target());
                    if (seen.add(next)) {
                        todo.add(next);
                    }
                }
            }
        }
        return Optional.empty();
    }
}
