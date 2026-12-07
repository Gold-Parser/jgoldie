package com.github.rnapoles.jgoldie.grmc.lalr;

import com.github.rnapoles.jgoldie.grmc.ConflictPolicy;
import com.github.rnapoles.jgoldie.grmc.Diagnostics;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.LalrState;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.IntFunction;

/**
 * Generates an LALR(1) parse table.
 *
 * <p>The steps are: build the LR(0) automaton for the grammar augmented with {@code <S'> ::= Start EOF};
 * work out which terminals can begin each symbol and which symbols can vanish; derive lookaheads for every
 * item (those that arise on their own and those inherited from other items); and finally turn items into
 * shift, reduce, goto and accept actions. A shift/reduce conflict is resolved in favour of the shift and
 * reported as a warning.
 */
public final class LalrGenerator {

    /** An LR(0) item together with the lookahead terminals computed for it. */
    private static final class Item {
        final int ruleId;
        final int marker;
        State stateOf;
        State gotoState;
        final BitSet lookaheads = new BitSet();
        final List<Item> inheritors = new ArrayList<>();

        Item(int ruleId, int marker) {
            this.ruleId = ruleId;
            this.marker = marker;
        }
    }

    private static final class State {
        int id;
        List<Item> items = new ArrayList<>();
        int kernelSize;
        boolean[] hasShift;
    }

    private final List<Symbol> symbols;
    private final List<Rule> rules;
    private final int terminalCount;
    private final int eofSymbolIndex;
    private final int startRuleId;
    private final int rootSymbolId;
    private final boolean goldCompatibility;
    private final Diagnostics diagnostics;
    private final Token errorLocation;
    private final IntFunction<String> ruleText;
    private IntFunction<Token> ruleLocation = id -> null;
    private ConflictPolicy conflictPolicy = ConflictPolicy.SHIFT;

    private final List<List<Integer>> rulesBySymbol = new ArrayList<>();
    private BitSet[] firstTerminals;
    private boolean[] derivesEmpty;

    /**
     * @param symbols       the grammar's symbols, terminals first
     * @param rules         the grammar's rules (the augmented start rule is added internally)
     * @param terminalCount how many of the leading symbols are terminals
     * @param ruleText      renders a rule for messages
     */
    public LalrGenerator(List<Symbol> symbols, List<Rule> rules, int startSymbolIndex, int eofSymbolIndex,
                         int terminalCount, boolean goldCompatibility, Diagnostics diagnostics,
                         Token errorLocation, IntFunction<String> ruleText) {
        this(symbols, rules, startSymbolIndex, eofSymbolIndex, terminalCount, goldCompatibility, diagnostics,
                errorLocation, ruleText, false);
    }

    /** @param collectAnalysis also keep the item sets and conflicts in {@link LalrResult#analysis()} */
    public LalrGenerator(List<Symbol> symbols, List<Rule> rules, int startSymbolIndex, int eofSymbolIndex,
                         int terminalCount, boolean goldCompatibility, Diagnostics diagnostics,
                         Token errorLocation, IntFunction<String> ruleText, boolean collectAnalysis) {
        this.rootSymbolId = symbols.size();
        this.startRuleId = rules.size();
        List<Symbol> augmentedSymbols = new ArrayList<>(symbols);
        augmentedSymbols.add(new Symbol("<S'>", SymbolType.NON_TERMINAL, rootSymbolId));
        List<Rule> augmentedRules = new ArrayList<>(rules);
        augmentedRules.add(new Rule(rootSymbolId, List.of(startSymbolIndex, eofSymbolIndex)));

        this.symbols = augmentedSymbols;
        this.rules = augmentedRules;
        this.terminalCount = terminalCount;
        this.eofSymbolIndex = eofSymbolIndex;
        this.goldCompatibility = goldCompatibility;
        this.diagnostics = diagnostics;
        this.errorLocation = errorLocation;
        this.ruleText = ruleText;

        for (int i = 0; i < augmentedSymbols.size(); i++) {
            rulesBySymbol.add(new ArrayList<>());
        }
        for (int ruleId = 0; ruleId < augmentedRules.size(); ruleId++) {
            rulesBySymbol.get(augmentedRules.get(ruleId).symbolIndex()).add(ruleId);
        }
    }

    public LalrResult generate() {
        List<State> states = buildStates();
        markShifts(states);
        computeFirstTerminals();
        Conflicts conflicts = new Conflicts();
        deriveLookaheads(states, conflicts);
        // The analysis is always built: explaining a conflict with an example needs the items and lookaheads.
        LalrAnalysis analysis = analysisOf(states, conflicts);
        conflicts.report(analysis);
        List<LalrState> table = buildTable(states);
        return new LalrResult(table, 0, Optional.of(analysis));
    }

    // ---- LR(0) automaton -----------------------------------------------------------------------

    private List<Integer> rhs(int ruleId) {
        return rules.get(ruleId).subSymbolIndices();
    }

    /** The symbol right after the item's marker, or -1 if the marker is at the end. */
    private int symbolAfterMarker(Item item) {
        List<Integer> rhs = rhs(item.ruleId);
        return item.marker < rhs.size() ? rhs.get(item.marker) : -1;
    }

    private boolean isNonTerminalAfterMarker(Item item) {
        int symbol = symbolAfterMarker(item);
        return symbol != -1 && symbols.get(symbol).type() == SymbolType.NON_TERMINAL;
    }

    private List<State> buildStates() {
        List<State> states = new ArrayList<>();
        Map<ItemSetKey, State> byKernel = new HashMap<>();
        Deque<State> pending = new ArrayDeque<>();

        State start = new State();
        start.items.add(new Item(startRuleId, 0));
        register(start, states, byKernel, pending);

        while (!pending.isEmpty()) {
            State state = pending.poll();
            state.items = closureOf(state.items);

            TreeMap<Integer, List<Item>> bySymbol = new TreeMap<>();
            for (Item item : state.items) {
                int symbol = symbolAfterMarker(item);
                if (symbol != -1) {
                    bySymbol.computeIfAbsent(symbol, k -> new ArrayList<>()).add(item);
                }
            }
            for (Map.Entry<Integer, List<Item>> entry : bySymbol.entrySet()) {
                List<Item> group = entry.getValue();
                // Nothing follows the end-of-file marker, so there is no state for "<S'> ::= Start EOF {DOT}".
                boolean afterEof = entry.getKey() == eofSymbolIndex
                        && group.stream().anyMatch(i -> i.ruleId == startRuleId && i.marker == 1);
                if (afterEof) {
                    continue;
                }
                State target = register(kernelAfter(group), states, byKernel, pending);
                group.forEach(item -> item.gotoState = target);
            }
        }
        return states;
    }

    /** The kernel of the state reached by moving the marker past the symbol in each of {@code group}. */
    private static State kernelAfter(List<Item> group) {
        State kernel = new State();
        for (Item item : group) {
            boolean exists = kernel.items.stream().anyMatch(i -> i.ruleId == item.ruleId && i.marker == item.marker + 1);
            if (!exists) {
                kernel.items.add(new Item(item.ruleId, item.marker + 1));
            }
        }
        return kernel;
    }

    /** Returns the existing state with the same kernel, or numbers and queues this one. */
    private static State register(State state, List<State> states, Map<ItemSetKey, State> byKernel,
                                  Deque<State> pending) {
        long[] keyItems = state.items.stream().mapToLong(i -> ((long) i.ruleId << 32) | i.marker).toArray();
        ItemSetKey key = new ItemSetKey(keyItems);
        State existing = byKernel.get(key);
        if (existing != null) {
            return existing;
        }
        state.kernelSize = state.items.size();
        state.id = states.size();
        states.add(state);
        byKernel.put(key, state);
        pending.add(state);
        return state;
    }

    /** Adds, for every non-terminal after a marker, the starting items of that non-terminal's rules. */
    private List<Item> closureOf(List<Item> kernel) {
        List<Item> items = new ArrayList<>(kernel);
        boolean[] hasStartingItem = new boolean[rules.size()];
        for (Item item : items) {
            if (item.marker == 0) {
                hasStartingItem[item.ruleId] = true;
            }
        }
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            if (!isNonTerminalAfterMarker(item)) {
                continue;
            }
            for (int ruleId : rulesBySymbol.get(symbolAfterMarker(item))) {
                if (!hasStartingItem[ruleId]) {
                    hasStartingItem[ruleId] = true;
                    items.add(new Item(ruleId, 0));
                }
            }
        }
        return items;
    }

    private void markShifts(List<State> states) {
        for (State state : states) {
            state.hasShift = new boolean[terminalCount];
            for (Item item : state.items) {
                item.stateOf = state;
                if (item.gotoState != null && !isNonTerminalAfterMarker(item)) {
                    state.hasShift[symbolAfterMarker(item)] = true;
                }
            }
        }
    }

    // ---- FIRST sets and nullability ------------------------------------------------------------

    private void computeFirstTerminals() {
        firstTerminals = new BitSet[symbols.size()];
        derivesEmpty = new boolean[symbols.size()];
        for (int i = 0; i < symbols.size(); i++) {
            firstTerminals[i] = new BitSet();
            if (symbols.get(i).type() != SymbolType.NON_TERMINAL) {
                firstTerminals[i].set(i);
            }
        }

        boolean changed;
        do {
            changed = false;
            for (Rule rule : rules) {
                int lhs = rule.symbolIndex();
                boolean allDeriveEmpty = true;
                for (int symbol : rule.subSymbolIndices()) {
                    BitSet before = (BitSet) firstTerminals[lhs].clone();
                    firstTerminals[lhs].or(firstTerminals[symbol]);
                    changed |= !before.equals(firstTerminals[lhs]);
                    if (!derivesEmpty[symbol]) {
                        allDeriveEmpty = false;
                        break;
                    }
                }
                if (allDeriveEmpty && !derivesEmpty[lhs]) {
                    derivesEmpty[lhs] = true;
                    changed = true;
                }
            }
        } while (changed);
    }

    /** The terminals that can begin a derivation of the given symbol sequence. */
    private BitSet firstTerminalsOf(List<Integer> sequence) {
        BitSet first = new BitSet();
        for (int symbol : sequence) {
            first.or(firstTerminals[symbol]);
            if (!derivesEmpty[symbol]) {
                break;
            }
        }
        return first;
    }

    private boolean allDeriveEmpty(List<Integer> sequence) {
        return sequence.stream().allMatch(symbol -> derivesEmpty[symbol]);
    }

    // ---- lookaheads ----------------------------------------------------------------------------

    /** Shift/reduce conflicts found while deriving lookaheads, by (state, terminal). */
    private final class Conflicts {
        private final TreeMap<Long, List<Integer>> reducingRules = new TreeMap<>();

        void add(int stateId, int terminal, int ruleId) {
            List<Integer> found = reducingRules.computeIfAbsent(((long) stateId << 32) | terminal, k -> new ArrayList<>());
            if (!found.contains(ruleId)) {
                found.add(ruleId);
            }
        }

        List<LalrAnalysis.ShiftReduceConflict> asList() {
            List<LalrAnalysis.ShiftReduceConflict> list = new ArrayList<>();
            reducingRules.forEach((key, ruleIds) -> list.add(
                    new LalrAnalysis.ShiftReduceConflict((int) (key >> 32), (int) (long) key, ruleIds)));
            return list;
        }

        void report(LalrAnalysis analysis) {
            ConflictExplainer explainer = new ConflictExplainer(analysis);
            reducingRules.forEach((key, ruleIds) -> {
                int stateId = (int) (key >> 32);
                int terminal = (int) (long) key;
                StringBuilder rulesText = new StringBuilder();
                ruleIds.forEach(ruleId -> rulesText.append("\n    ").append(ruleText.apply(ruleId)));
                Token at = ruleLocation.apply(ruleIds.get(0));
                boolean strict = conflictPolicy == ConflictPolicy.STRICT;
                String message = ((strict ? "Shift-Reduce conflict:\n" : "Shift-Reduce conflict, assuming shift:\n")
                                + "  In LALR State #%s\n"
                                + "  Either shift: %s\n"
                                + "  Or reduce a rule: %s\n%s")
                                .formatted(stateId, symbols.get(terminal).name(), rulesText,
                                        explainer.shiftReduce(stateId, terminal, ruleIds));
                Token location = at != null ? at : errorLocation;
                if (strict) {
                    diagnostics.error(location, message);
                } else {
                    diagnostics.warning(location, message);
                }
            });
        }
    }

    /** With {@link ConflictPolicy#STRICT} a shift/reduce conflict is reported as an error instead of a warning. */
    public LalrGenerator withConflictPolicy(ConflictPolicy policy) {
        this.conflictPolicy = policy;
        return this;
    }

    /** Reports conflicts at the grammar rule involved instead of at the error location. */
    public LalrGenerator withRuleLocations(IntFunction<Token> locations) {
        this.ruleLocation = locations;
        return this;
    }

    private void deriveLookaheads(List<State> states, Conflicts conflicts) {
        for (State state : states) {
            for (Item item : state.items) {
                collectLookaheadSources(state, item, conflicts);
            }
        }
        propagateLookaheads(states, conflicts);
    }

    /**
     * For one item {@code A ::= alpha . B beta}: its marker-advanced twin inherits its lookaheads, and every
     * starting item of {@code B} gets FIRST(beta) as spontaneous lookaheads (and inherits ours if beta can vanish).
     */
    private void collectLookaheadSources(State state, Item item, Conflicts conflicts) {
        List<Integer> rhs = rhs(item.ruleId);
        if (item.marker >= rhs.size()) {
            return;
        }
        if (item.gotoState != null) {
            for (Item twin : item.gotoState.items) {
                if (twin.ruleId == item.ruleId && twin.marker == item.marker + 1) {
                    item.inheritors.add(twin);
                }
            }
        }
        if (!isNonTerminalAfterMarker(item)) {
            return;
        }

        List<Integer> beta = rhs.subList(item.marker + 1, rhs.size());
        BitSet spontaneous = firstTerminalsOf(beta);
        boolean betaVanishes = allDeriveEmpty(beta);
        int nonTerminal = symbolAfterMarker(item);

        for (Item starting : state.items) {
            if (starting.marker != 0 || rules.get(starting.ruleId).symbolIndex() != nonTerminal) {
                continue;
            }
            for (int terminal = spontaneous.nextSetBit(0); terminal >= 0; terminal = spontaneous.nextSetBit(terminal + 1)) {
                addLookahead(starting, terminal, conflicts);
            }
            if (betaVanishes) {
                item.inheritors.add(starting);
            }
        }
    }

    private void propagateLookaheads(List<State> states, Conflicts conflicts) {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (State state : states) {
                for (Item item : state.items) {
                    for (Item inheritor : item.inheritors) {
                        for (int la = item.lookaheads.nextSetBit(0); la >= 0; la = item.lookaheads.nextSetBit(la + 1)) {
                            changed |= addLookahead(inheritor, la, conflicts);
                        }
                    }
                }
            }
        }
    }

    /**
     * Adds a lookahead unless the item is a reduction in a state that can also shift that terminal; in that
     * case the shift wins and the conflict is noted.
     *
     * @return true if the item gained a lookahead
     */
    private boolean addLookahead(Item item, int terminal, Conflicts conflicts) {
        boolean isReduction = item.gotoState == null;
        if (isReduction && item.stateOf.hasShift[terminal]) {
            conflicts.add(item.stateOf.id, terminal, item.ruleId);
            return false;
        }
        if (item.lookaheads.get(terminal)) {
            return false;
        }
        item.lookaheads.set(terminal);
        return true;
    }

    // ---- analysis ------------------------------------------------------------------------------

    private LalrAnalysis analysisOf(List<State> states, Conflicts conflicts) {
        List<LalrAnalysis.StateInfo> infos = new ArrayList<>(states.size());
        for (State state : states) {
            List<LalrAnalysis.Item> items = new ArrayList<>(state.items.size());
            Map<Integer, Integer> transitions = new TreeMap<>();
            for (int i = 0; i < state.items.size(); i++) {
                Item item = state.items.get(i);
                List<Integer> lookaheads = new ArrayList<>();
                for (int la = item.lookaheads.nextSetBit(0); la >= 0; la = item.lookaheads.nextSetBit(la + 1)) {
                    lookaheads.add(la);
                }
                items.add(new LalrAnalysis.Item(item.ruleId, item.marker, i < state.kernelSize, lookaheads));
                if (item.gotoState != null) {
                    transitions.put(symbolAfterMarker(item), item.gotoState.id);
                }
            }
            infos.add(new LalrAnalysis.StateInfo(state.id, items, transitions));
        }
        return new LalrAnalysis(symbols, rules, startRuleId, infos, conflicts.asList());
    }

    // ---- final table ---------------------------------------------------------------------------

    private List<LalrState> buildTable(List<State> states) {
        List<LalrState> table = new ArrayList<>(states.size());
        for (State state : states) {
            LinkedHashSet<LalrAction> actions = new LinkedHashSet<>();
            for (Item item : state.items) {
                if (item.ruleId == startRuleId && item.marker == 1) {
                    actions.add(new LalrAction(eofSymbolIndex, LalrActionType.ACCEPT, 0));
                } else if (item.gotoState == null) {
                    for (int la = item.lookaheads.nextSetBit(0); la >= 0; la = item.lookaheads.nextSetBit(la + 1)) {
                        actions.add(new LalrAction(la, LalrActionType.REDUCE, item.ruleId));
                    }
                } else {
                    int symbol = symbolAfterMarker(item);
                    LalrActionType type = symbols.get(symbol).type() == SymbolType.NON_TERMINAL
                            ? LalrActionType.GOTO : LalrActionType.SHIFT;
                    actions.add(new LalrAction(symbol, type, item.gotoState.id));
                }
            }
            List<LalrAction> ordered = new ArrayList<>(actions);
            if (goldCompatibility) {
                sortLikeGold(ordered);
            }
            table.add(new LalrState(ordered));
        }
        return table;
    }

    /** GOLD lists actions as accept, shift, goto, reduce, each group by ascending symbol. */
    private static void sortLikeGold(List<LalrAction> actions) {
        Comparator<LalrAction> byGroup = Comparator.comparingInt(a -> switch (a.type()) {
            case ACCEPT -> 0;
            case SHIFT -> 1;
            case GOTO -> 2;
            case REDUCE -> 3;
        });
        actions.sort(byGroup.thenComparingInt(LalrAction::symbolId));
    }
}
