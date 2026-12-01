package com.github.rnapoles.jgoldie.grmc.dfa;

import com.github.rnapoles.jgoldie.grmc.Diagnostics;
import com.github.rnapoles.jgoldie.grmc.StateNumbering;
import com.github.rnapoles.jgoldie.grmc.ast.CharSetResolver;
import com.github.rnapoles.jgoldie.grmc.ast.NameTable;
import com.github.rnapoles.jgoldie.grmc.ast.TerminalDef;
import com.github.rnapoles.jgoldie.grmc.nfa.AnsiMapping;
import com.github.rnapoles.jgoldie.grmc.nfa.CaseInsensitiveMapping;
import com.github.rnapoles.jgoldie.grmc.nfa.EpsilonClosures;
import com.github.rnapoles.jgoldie.grmc.nfa.NfaEdge;
import com.github.rnapoles.jgoldie.grmc.nfa.NfaFactory;
import com.github.rnapoles.jgoldie.grmc.nfa.NfaFragment;
import com.github.rnapoles.jgoldie.grmc.nfa.NfaState;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntFunction;

/**
 * Generates the lexer DFA: one NFA per terminal, joined, optionally widened for case-insensitivity and the
 * ANSI character mapping, converted to a DFA by subset construction, and finally flattened into a table of
 * states whose edges refer to a shared list of character sets.
 */
public final class DfaGenerator {
    private final NameTable<TerminalDef> terminals;
    private final CharSetResolver charSets;
    private final boolean caseSensitive;
    private final boolean ansiMapping;
    private final Diagnostics diagnostics;
    private final Token errorLocation;
    private final IntFunction<String> symbolName;

    private final Map<Integer, TerminalDef> terminalsById = new HashMap<>();
    private final java.util.Set<String> overlapsWarned = new java.util.HashSet<>();

    /**
     * @param symbolName names a symbol by its table index (for messages)
     * @param errorLocation where problems that are not tied to a particular token are reported
     */
    public DfaGenerator(NameTable<TerminalDef> terminals, CharSetResolver charSets, boolean caseSensitive,
                        boolean ansiMapping, Diagnostics diagnostics, Token errorLocation,
                        IntFunction<String> symbolName) {
        this.terminals = terminals;
        this.charSets = charSets;
        this.caseSensitive = caseSensitive;
        this.ansiMapping = ansiMapping;
        this.diagnostics = diagnostics;
        this.errorLocation = errorLocation;
        this.symbolName = symbolName;
        terminals.entries().forEach(e -> terminalsById.put(e.value().id(), e.value()));
    }

    public DfaResult generate() {
        List<NfaState> nfaStates = buildNfa();
        if (!caseSensitive) {
            new CaseInsensitiveMapping().applyTo(nfaStates);
        }
        if (ansiMapping) {
            new AnsiMapping().applyTo(nfaStates);
        }

        List<RawDfaState> dfaStates = convertToDfa(nfaStates);
        List<CharSet> charSetTable = buildCharSets(dfaStates);

        List<DfaState> table = new ArrayList<>(dfaStates.size());
        for (RawDfaState state : dfaStates) {
            boolean accept = state.acceptSymbolId() != -1;
            table.add(new DfaState(accept, state.acceptSymbolId(), state.finalEdges()));
        }
        return new DfaResult(table, charSetTable, 0, nfaStates);
    }

    // ---- NFA -----------------------------------------------------------------------------------

    private List<NfaState> buildNfa() {
        NfaFactory factory = new NfaFactory(charSets);
        List<NameTable.Entry<TerminalDef>> byId = new ArrayList<>(terminals.entries());
        byId.sort(Comparator.comparingInt(e -> e.value().id()));

        NfaFragment all = NfaFragment.EMPTY;
        for (NameTable.Entry<TerminalDef> entry : byId) {
            TerminalDef terminal = entry.value();
            SymbolType type = terminal.type();
            if (type == SymbolType.NON_TERMINAL || type == SymbolType.EOF || type == SymbolType.ERROR) {
                continue;
            }
            if (terminal.isVirtual() || terminal.regex() == null) {
                continue; // e.g. Whitespace with "Auto Whitespace" = False and no definition
            }
            NfaFragment fragment = factory.build(terminal.regex());
            if (fragment.isEmpty()) {
                continue;
            }
            fragment.end().accept(terminal.id(), terminal.id() >= 0 ? entry.name() : "");
            all = NfaFragment.branchHeads(all, fragment);
        }
        if (all.isEmpty()) {
            all = NfaFragment.closed(NfaEdge.EPSILON);
        }
        return StateNumbering.assign(all.start());
    }

    // ---- NFA -> DFA ----------------------------------------------------------------------------

    private List<RawDfaState> convertToDfa(List<NfaState> nfaStates) {
        EpsilonClosures closures = new EpsilonClosures(nfaStates);
        Map<StateSetKey, RawDfaState> known = new HashMap<>();
        List<RawDfaState> created = new ArrayList<>();
        Deque<RawDfaState> todo = new ArrayDeque<>();

        RawDfaState start = new RawDfaState(closures.of(0));
        reportZeroLengthTerminals(start, nfaStates);
        known.put(new StateSetKey(start.nfaStateIds()), start);
        created.add(start);
        todo.push(start);

        while (!todo.isEmpty()) {
            RawDfaState state = todo.pop();
            for (Transition transition : transitionsOf(state, nfaStates)) {
                int[] reachable = closures.ofAll(transition.targets());
                StateSetKey key = new StateSetKey(reachable);
                RawDfaState target = known.get(key);
                if (target == null) {
                    target = new RawDfaState(reachable);
                    known.put(key, target);
                    created.add(target);
                    todo.push(target);
                }
                for (int input : transition.inputs()) {
                    state.inputsByTarget().computeIfAbsent(target, t -> new RawDfaState.IntList()).add(input);
                }
            }
        }

        created.forEach(state -> resolveAcceptSymbol(state, nfaStates));
        reportAmbiguousTerminals(created);
        return StateNumbering.assign(start).stream().toList();
    }

    private void reportZeroLengthTerminals(RawDfaState start, List<NfaState> nfaStates) {
        for (int id : start.nfaStateIds()) {
            NfaState state = nfaStates.get(id);
            if (state.acceptSymbolId() != -1) {
                diagnostics.error(locationOf(state.acceptSymbolName()),
                        "Terminal '%s' can be zero-length".formatted(state.acceptSymbolName()));
            }
        }
    }

    /** All characters that lead from a DFA state to the same set of NFA states. */
    private record Transition(int[] targets, List<Integer> inputs) {}

    /**
     * Groups the NFA edges leaving a DFA state by input character, then merges the characters whose
     * target sets are identical. Characters are visited in ascending order.
     */
    private static List<Transition> transitionsOf(RawDfaState state, List<NfaState> nfaStates) {
        int edgeCount = 0;
        for (int id : state.nfaStateIds()) {
            edgeCount += nfaStates.get(id).edges().size();
        }
        long[] pairs = new long[edgeCount];
        int n = 0;
        for (int id : state.nfaStateIds()) {
            for (NfaEdge edge : nfaStates.get(id).edges()) {
                if (!edge.isEpsilon()) {
                    pairs[n++] = ((long) edge.input() << 32) | edge.target().id();
                }
            }
        }
        Arrays.sort(pairs, 0, n);

        Map<StateSetKey, Transition> merged = new LinkedHashMap<>();
        int i = 0;
        while (i < n) {
            int input = (int) (pairs[i] >> 32);
            int groupEnd = i;
            while (groupEnd < n && (int) (pairs[groupEnd] >> 32) == input) {
                groupEnd++;
            }
            int[] targets = new int[groupEnd - i];
            int count = 0;
            for (; i < groupEnd; i++) {
                int target = (int) pairs[i];
                if (count == 0 || targets[count - 1] != target) {
                    targets[count++] = target;
                }
            }
            int[] distinct = Arrays.copyOf(targets, count);
            merged.computeIfAbsent(new StateSetKey(distinct), k -> new Transition(distinct, new ArrayList<>()))
                    .inputs().add(input);
        }
        List<Transition> result = new ArrayList<>(merged.values());
        // GOLD numbers the new states in terminal order, not in character order.
        result.sort(Comparator.comparingInt(tr -> tr.targets()[0]));
        return result;
    }

    /**
     * Decides which terminal a DFA state accepts. If several terminals match the same text, those that cannot
     * repeat unboundedly win; if more than one of those remain, the state stays ambiguous.
     */
    private void resolveAcceptSymbol(RawDfaState state, List<NfaState> nfaStates) {
        List<Integer> ambiguous = state.ambiguousAcceptIds();
        for (int nfaId : state.nfaStateIds()) {
            NfaState nfaState = nfaStates.get(nfaId);
            if (nfaState.acceptSymbolId() == -1) {
                continue;
            }
            if (state.acceptSymbolId() == -1) {
                state.accept(nfaState.acceptSymbolId(), nfaState.acceptSymbolName());
            } else {
                if (ambiguous.isEmpty()) {
                    ambiguous.add(state.acceptSymbolId());
                }
                if (!ambiguous.contains(nfaState.acceptSymbolId())) {
                    ambiguous.add(nfaState.acceptSymbolId());
                }
            }
        }
        if (ambiguous.size() <= 1) {
            return;
        }
        // Whitespace is noise: where it overlaps a real terminal (e.g. a string terminal that is meant to contain
        // spaces), the real terminal wins, as in the GOLD Parser Builder.
        List<Integer> noise = ambiguous.stream()
                .filter(id -> terminalsById.get(id).type() == SymbolType.WHITESPACE).toList();
        if (!noise.isEmpty() && noise.size() < ambiguous.size()) {
            int winner = ambiguous.stream().filter(id -> !noise.contains(id)).findFirst().orElseThrow();
            for (int id : noise) {
                if (overlapsWarned.add(symbolName.apply(id) + "/" + symbolName.apply(winner))) {
                    diagnostics.warning(locationOf(symbolName.apply(winner)), "Terminal '%s' overlaps '%s'; '%s' takes precedence"
                            .formatted(symbolName.apply(winner), symbolName.apply(id), symbolName.apply(winner)));
                }
            }
            ambiguous.removeAll(noise);
            if (ambiguous.size() == 1) {
                state.accept(ambiguous.get(0), symbolName.apply(ambiguous.get(0)));
                ambiguous.clear();
                return;
            }
        }
        int highest = 0;
        for (int symbolId : ambiguous) {
            highest = Math.max(highest, terminalsById.get(symbolId).priority());
        }
        if (highest > 0) {
            int highestPriority = highest;
            ambiguous.removeIf(id -> terminalsById.get(id).priority() != highestPriority);
            if (ambiguous.size() == 1) {
                state.accept(ambiguous.get(0), symbolName.apply(ambiguous.get(0)));
                ambiguous.clear();
            }
        }
    }

    /** Where the terminal is written in the grammar; the grammar's root if that is not known. */
    private Token locationOf(String terminalName) {
        TerminalDef def = terminals.get(terminalName);
        return def != null && def.location() != null ? def.location() : errorLocation;
    }

    private void reportAmbiguousTerminals(List<RawDfaState> states) {
        for (RawDfaState state : states) {
            if (state.ambiguousAcceptIds().isEmpty()) {
                continue;
            }
            StringBuilder names = new StringBuilder();
            Token where = null;
            for (int id : state.ambiguousAcceptIds()) {
                if (where == null) {
                    where = locationOf(symbolName.apply(id));
                }
                if (names.length() > 0) {
                    names.append(' ');
                }
                names.append('\'').append(symbolName.apply(id)).append('\'');
            }
            diagnostics.error(where, "Ambiguous terminals: " + names);
        }
    }

    // ---- character sets and final table --------------------------------------------------------

    /** Gives each distinct set of characters an index and rewrites every state's edges to use them. */
    private static List<CharSet> buildCharSets(List<RawDfaState> states) {
        List<CharSet> table = new ArrayList<>();
        Map<CharSet, Integer> indexOf = new HashMap<>();

        for (RawDfaState state : states) {
            TreeMap<Integer, RawDfaState> targetsById = new TreeMap<>();
            for (RawDfaState target : state.inputsByTarget().keySet()) {
                targetsById.put(target.id(), target);
            }
            for (RawDfaState target : targetsById.values()) {
                CharSet inputs = CharSet.ofCodePoints(state.inputsTo(target));
                Integer index = indexOf.get(inputs);
                if (index == null) {
                    index = table.size();
                    table.add(inputs);
                    indexOf.put(inputs, index);
                }
                state.finalEdges().add(new DfaEdge(index, target.id()));
            }
        }
        return table;
    }
}
