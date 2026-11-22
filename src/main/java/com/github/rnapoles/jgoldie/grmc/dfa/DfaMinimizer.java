package com.github.rnapoles.jgoldie.grmc.dfa;

import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Merges DFA states that cannot be told apart, so the lexer table gets smaller without changing what the lexer does.
 *
 * <p>Two states are merged only if they accept the same terminal (or neither accepts) and, for <em>every</em>
 * character, either both have no transition or both lead to states that are themselves merged. A missing transition
 * counts as a result of its own. This is stricter than "accepts the same language": the lexer reports an error token
 * covering everything it consumed before it got stuck, so where it gets stuck must not move. For that reason states
 * from which no accepting state can be reached are kept.
 *
 * <p>The method is partition refinement: start from the partition by accepted terminal and split blocks until the
 * transitions of all states in a block agree. The result is the smallest DFA with this behaviour. Surviving states keep
 * their relative order (so the initial state stays first if it was), and the character-set table is rebuilt.
 */
public final class DfaMinimizer {

    private DfaMinimizer() {}

    /** The same DFA with indistinguishable states merged. The NFA information is carried over unchanged. */
    public static DfaResult minimize(DfaResult dfa) {
        List<DfaState> states = dfa.table();
        int count = states.size();
        int[][] segments = new int[count][];
        for (int i = 0; i < count; i++) {
            segments[i] = segmentsOf(i, states.get(i), dfa.charSets());
        }

        int[] block = refine(states, segments);
        return rebuild(dfa, block);
    }

    // ---- refinement --------------------------------------------------------------------------------

    /** For each state, the block it ends up in. */
    private static int[] refine(List<DfaState> states, int[][] segments) {
        int count = states.size();
        int[] block = new int[count];
        Map<Integer, Integer> byAccept = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            DfaState state = states.get(i);
            int acceptKey = state.accept() ? state.acceptSymbolIndex() : -1;
            block[i] = byAccept.computeIfAbsent(acceptKey, k -> byAccept.size());
        }
        int blockCount = byAccept.size();

        while (true) {
            Map<Signature, Integer> ids = new LinkedHashMap<>();
            int[] next = new int[count];
            for (int i = 0; i < count; i++) {
                next[i] = ids.computeIfAbsent(signatureOf(i, block, segments[i]), k -> ids.size());
            }
            if (ids.size() == blockCount) {
                return block; // nothing was split: the partition is stable
            }
            block = next;
            blockCount = ids.size();
        }
    }

    /**
     * The state's current block followed by its transitions as {@code start, end, targetBlock} triples over code
     * points, with neighbouring ranges that lead to the same block joined, so equal behaviour gives equal signatures.
     */
    private static Signature signatureOf(int state, int[] block, int[] segments) {
        int[] values = new int[1 + segments.length];
        int n = 0;
        values[n++] = block[state];
        for (int i = 0; i < segments.length; i += 3) {
            int start = segments[i];
            int end = segments[i + 1];
            int targetBlock = block[segments[i + 2]];
            boolean joinsPrevious = n > 1 && values[n - 1] == targetBlock && values[n - 2] + 1 == start;
            if (joinsPrevious) {
                values[n - 2] = end;
            } else {
                values[n++] = start;
                values[n++] = end;
                values[n++] = targetBlock;
            }
        }
        return new Signature(Arrays.copyOf(values, n));
    }

    /** The state's transitions as {@code start, end, target} triples sorted by start. */
    private static int[] segmentsOf(int state, DfaState dfaState, List<CharSet> charSets) {
        List<int[]> triples = new ArrayList<>();
        for (DfaEdge edge : dfaState.edges()) {
            for (CharSet.Range range : charSets.get(edge.charSetIndex()).ranges()) {
                triples.add(new int[] {range.start(), range.end(), edge.targetStateIndex()});
            }
        }
        triples.sort((a, b) -> Integer.compare(a[0], b[0]));
        int[] flat = new int[triples.size() * 3];
        int previousEnd = -1;
        for (int i = 0; i < triples.size(); i++) {
            int[] t = triples.get(i);
            if (t[0] <= previousEnd) {
                throw new IllegalArgumentException("DFA state " + state + " has edges whose character sets overlap");
            }
            previousEnd = t[1];
            System.arraycopy(t, 0, flat, i * 3, 3);
        }
        return flat;
    }

    // ---- building the smaller table ------------------------------------------------------------------

    private static DfaResult rebuild(DfaResult dfa, int[] block) {
        List<DfaState> old = dfa.table();

        // Number the blocks by their lowest old state, and remember that state as the block's representative.
        Map<Integer, Integer> newIndexOfBlock = new HashMap<>();
        List<Integer> representatives = new ArrayList<>();
        for (int i = 0; i < old.size(); i++) {
            if (!newIndexOfBlock.containsKey(block[i])) {
                newIndexOfBlock.put(block[i], representatives.size());
                representatives.add(i);
            }
        }

        List<CharSet> charSets = new ArrayList<>();
        Map<CharSet, Integer> charSetIndex = new HashMap<>();
        List<DfaState> table = new ArrayList<>(representatives.size());
        for (int representative : representatives) {
            DfaState state = old.get(representative);

            TreeMap<Integer, CharSet> charactersByTarget = new TreeMap<>();
            for (DfaEdge edge : state.edges()) {
                int target = newIndexOfBlock.get(block[edge.targetStateIndex()]);
                charactersByTarget.merge(target, dfa.charSets().get(edge.charSetIndex()), CharSet::union);
            }
            List<DfaEdge> edges = new ArrayList<>();
            charactersByTarget.forEach((target, characters) -> {
                Integer index = charSetIndex.get(characters);
                if (index == null) {
                    index = charSets.size();
                    charSets.add(characters);
                    charSetIndex.put(characters, index);
                }
                edges.add(new DfaEdge(index, target));
            });
            table.add(new DfaState(state.accept(), state.acceptSymbolIndex(), edges));
        }
        int initial = newIndexOfBlock.get(block[dfa.initialState()]);
        return new DfaResult(table, charSets, initial, dfa.nfaStates());
    }

    /** A hashable list of ints. */
    private record Signature(int[] values) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Signature signature && Arrays.equals(values, signature.values);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(values);
        }
    }
}
