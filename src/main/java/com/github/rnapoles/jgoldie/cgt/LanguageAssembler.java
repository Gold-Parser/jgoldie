package com.github.rnapoles.jgoldie.cgt;

import com.github.rnapoles.jgoldie.exception.LanguageLoadException;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.LalrState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Builds a {@link Language} from CGT records. Each record type has its own handler, registered in a
 * lookup table, so supporting a new record type means adding one entry rather than editing a long if-chain.
 */
final class LanguageAssembler {
    private final Map<CgtEntryType, BiConsumer<CgtRecord, State>> handlers = new EnumMap<>(CgtEntryType.class);

    LanguageAssembler() {
        handlers.put(CgtEntryType.PARAMETERS, LanguageAssembler::parameters);
        handlers.put(CgtEntryType.TABLE_COUNTS, LanguageAssembler::tableCounts);
        handlers.put(CgtEntryType.INITIAL_STATES, LanguageAssembler::initialStates);
        handlers.put(CgtEntryType.CHARACTER_SET, LanguageAssembler::characterSet);
        handlers.put(CgtEntryType.SYMBOLS, LanguageAssembler::symbol);
        handlers.put(CgtEntryType.RULES, LanguageAssembler::rule);
        handlers.put(CgtEntryType.DFA_STATES, LanguageAssembler::dfaState);
        handlers.put(CgtEntryType.LALR_STATES, LanguageAssembler::lalrState);
    }

    Language assemble(List<CgtRecord> records, String filename) {
        State state = new State();
        for (CgtRecord record : records) {
            handlers.get(record.type()).accept(record, state);
        }
        return state.build(filename);
    }

    /** Everything collected while walking the records. */
    private static final class State {
        final Language.Builder builder = new Language.Builder();
        boolean parameters;
        boolean tableCounts;
        boolean initialStates;
        Symbol[] symbols;
        CharSet[] charSets;
        Rule[] rules;
        DfaState[] dfaStates;
        LalrState[] lalrStates;

        void requireTableCounts(CgtEntryType type) {
            if (!tableCounts) {
                throw new LanguageLoadException(
                        "TableCounts entry not yet found when trying to read %s entry".formatted(type.displayName()));
            }
        }

        Language build(String filename) {
            if (!parameters) {
                throw new LanguageLoadException("Parameters entry missing");
            }
            if (!tableCounts) {
                throw new LanguageLoadException("TableCounts entry missing");
            }
            if (!initialStates) {
                throw new LanguageLoadException("InitialStates entry missing");
            }
            return builder
                    .filename(filename)
                    .symbols(requireFilled("Symbols", symbols))
                    .charSets(requireFilled("CharacterSetTable", charSets))
                    .rules(requireFilled("Rules", rules))
                    .dfaStates(requireFilled("DFAStates", dfaStates))
                    .lalrStates(requireFilled("LALRStates", lalrStates))
                    .build();
        }

        private static <T> List<T> requireFilled(String table, T[] entries) {
            for (int i = 0; i < entries.length; i++) {
                if (entries[i] == null) {
                    throw new LanguageLoadException("%s entry #%d is missing".formatted(table, i));
                }
            }
            return Arrays.asList(entries);
        }
    }

    private static void once(boolean alreadySeen, CgtEntryType type) {
        if (alreadySeen) {
            throw new LanguageLoadException("Multiple %s entries".formatted(type.displayName()));
        }
    }

    private static int indexWithin(CgtRecord record, int size) {
        int index = record.intAt(0);
        if (index < 0 || index >= size) {
            throw new LanguageLoadException("Invalid %s index. Found %d, expected < %d"
                    .formatted(record.type().displayName(), index, size));
        }
        return index;
    }

    private static void parameters(CgtRecord r, State s) {
        once(s.parameters, r.type());
        s.builder.name(r.get(0).asString()).version(r.get(1).asString())
                .author(r.get(2).asString()).about(r.get(3).asString())
                .caseSensitive(r.get(4).asBoolean()).startSymbolIndex(r.intAt(5));
        s.parameters = true;
    }

    private static void tableCounts(CgtRecord r, State s) {
        once(s.tableCounts, r.type());
        s.symbols = new Symbol[r.intAt(0)];
        s.charSets = new CharSet[r.intAt(1)];
        s.rules = new Rule[r.intAt(2)];
        s.dfaStates = new DfaState[r.intAt(3)];
        s.lalrStates = new LalrState[r.intAt(4)];
        s.tableCounts = true;
    }

    private static void initialStates(CgtRecord r, State s) {
        once(s.initialStates, r.type());
        s.builder.initialDfaState(r.intAt(0)).initialLalrState(r.intAt(1));
        s.initialStates = true;
    }

    private static void characterSet(CgtRecord r, State s) {
        s.requireTableCounts(r.type());
        s.charSets[indexWithin(r, s.charSets.length)] = CharSet.of(r.get(1).asString());
    }

    private static void symbol(CgtRecord r, State s) {
        s.requireTableCounts(r.type());
        int index = indexWithin(r, s.symbols.length);
        SymbolType type = symbolType(r.intAt(2));
        String name = r.get(1).asString();
        s.symbols[index] = new Symbol(type == SymbolType.NON_TERMINAL ? "<" + name + ">" : name, type, index);
    }

    private static SymbolType symbolType(int code) {
        try {
            return SymbolType.fromCode(code);
        } catch (IllegalArgumentException e) {
            throw new LanguageLoadException(e.getMessage());
        }
    }

    private static void rule(CgtRecord r, State s) {
        s.requireTableCounts(r.type());
        int index = indexWithin(r, s.rules.length);
        List<Integer> subSymbols = new ArrayList<>();
        for (int i = 3; i < r.size(); i++) {
            subSymbols.add(r.intAt(i));
        }
        s.rules[index] = new Rule(r.intAt(1), subSymbols);
    }

    private static void dfaState(CgtRecord r, State s) {
        s.requireTableCounts(r.type());
        int index = indexWithin(r, s.dfaStates.length);
        List<DfaEdge> edges = new ArrayList<>();
        for (int i = 4; i + 1 < r.size(); i += 3) {
            edges.add(new DfaEdge(r.intAt(i), r.intAt(i + 1)));
        }
        s.dfaStates[index] = new DfaState(r.get(1).asBoolean(), r.intAt(2), edges);
    }

    private static void lalrState(CgtRecord r, State s) {
        s.requireTableCounts(r.type());
        int index = indexWithin(r, s.lalrStates.length);
        List<LalrAction> actions = new ArrayList<>();
        for (int i = 2; i + 2 < r.size(); i += 4) {
            actions.add(new LalrAction(r.intAt(i), actionType(r.intAt(i + 1)), r.intAt(i + 2)));
        }
        s.lalrStates[index] = new LalrState(actions);
    }

    private static LalrActionType actionType(int code) {
        try {
            return LalrActionType.fromCode(code);
        } catch (IllegalArgumentException e) {
            throw new LanguageLoadException(e.getMessage());
        }
    }
}
