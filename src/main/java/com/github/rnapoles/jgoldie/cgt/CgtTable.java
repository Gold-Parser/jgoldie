package com.github.rnapoles.jgoldie.cgt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The records of a possibly damaged CGT file, decoded without assuming that the tables are consistent
 * (indices may dangle, counts may be wrong), so that every record can be shown and checked.
 */
final class CgtTable {

    record Params(String name, String version, String author, String about, boolean caseSensitive, int startSymbol) {}

    record Counts(int symbols, int charSets, int rules, int dfaStates, int lalrStates) {}

    record Initial(int dfa, int lalr) {}

    record CharSetRec(int index, String chars) {}

    record Sym(int index, String name, int type) {}

    record Rule(int index, int head, List<Integer> body) {}

    record Edge(int charSet, int target) {}

    record Dfa(int index, boolean accept, int symbol, List<Edge> edges) {}

    record Act(int symbol, int type, int target) {}

    record Lalr(int index, List<Act> actions) {}

    /** A record as it appeared in the file; {@code parsed} is null when its values were unusable. */
    record Item(int ordinal, CgtRecord record, Object parsed) {
        CgtEntryType type() {
            return record.type();
        }
    }

    final CgtReader.Partial source;
    final List<Item> items = new ArrayList<>();
    final List<String[]> problems = new ArrayList<>();

    final Map<Integer, Sym> symbols = new HashMap<>();
    final Map<Integer, CharSetRec> charSets = new HashMap<>();
    final Map<Integer, Rule> rules = new HashMap<>();
    final Map<Integer, Dfa> dfaStates = new HashMap<>();
    final Map<Integer, Lalr> lalrStates = new HashMap<>();
    Params params;
    Counts counts;
    Initial initial;

    CgtTable(CgtReader.Partial source) {
        this.source = source;
        int ordinal = 0;
        for (CgtRecord record : source.records()) {
            Object parsed = null;
            try {
                parsed = decode(record);
            } catch (RuntimeException e) {
                problems.add(new String[] {"Malformed record",
                        "Record #%d (%s): %s".formatted(ordinal, record.type().displayName(), e.getMessage())});
            }
            items.add(new Item(ordinal++, record, parsed));
            index(parsed);
        }
    }

    private void index(Object parsed) {
        switch (parsed) {
            case Params p -> { if (params == null) { params = p; } }
            case Counts c -> { if (counts == null) { counts = c; } }
            case Initial i -> { if (initial == null) { initial = i; } }
            case CharSetRec c -> charSets.putIfAbsent(c.index(), c);
            case Sym s -> symbols.putIfAbsent(s.index(), s);
            case Rule r -> rules.putIfAbsent(r.index(), r);
            case Dfa d -> dfaStates.putIfAbsent(d.index(), d);
            case Lalr l -> lalrStates.putIfAbsent(l.index(), l);
            case null, default -> { }
        }
    }

    private Object decode(CgtRecord r) {
        return switch (r.type()) {
            case PARAMETERS -> new Params(str(r, 0), str(r, 1), str(r, 2), str(r, 3), r.get(4).asBoolean(), num(r, 5));
            case TABLE_COUNTS -> new Counts(num(r, 0), num(r, 1), num(r, 2), num(r, 3), num(r, 4));
            case INITIAL_STATES -> new Initial(num(r, 0), num(r, 1));
            case CHARACTER_SET -> new CharSetRec(num(r, 0), str(r, 1));
            case SYMBOLS -> new Sym(num(r, 0), str(r, 1), num(r, 2));
            case RULES -> {
                List<Integer> body = new ArrayList<>();
                for (int i = 3; i < r.size(); i++) {
                    body.add(num(r, i));
                }
                yield new Rule(num(r, 0), num(r, 1), body);
            }
            case DFA_STATES -> {
                if ((r.size() - 4) % 3 != 0) {
                    throw new IllegalStateException("edge list is not a multiple of 3 values");
                }
                List<Edge> edges = new ArrayList<>();
                for (int i = 4; i + 1 < r.size(); i += 3) {
                    edges.add(new Edge(num(r, i), num(r, i + 1)));
                }
                yield new Dfa(num(r, 0), r.get(1).asBoolean(), num(r, 2), edges);
            }
            case LALR_STATES -> {
                if ((r.size() - 2) % 4 != 0) {
                    throw new IllegalStateException("action list is not a multiple of 4 values");
                }
                List<Act> actions = new ArrayList<>();
                for (int i = 2; i + 2 < r.size(); i += 4) {
                    actions.add(new Act(num(r, i), num(r, i + 1), num(r, i + 2)));
                }
                yield new Lalr(num(r, 0), actions);
            }
        };
    }

    private static int num(CgtRecord r, int i) {
        if (i >= r.size()) {
            throw new IllegalStateException("value " + i + " is missing");
        }
        return switch (r.get(i)) {
            case CgtValue.Int n -> n.value();
            case CgtValue.Byte b -> b.value();
            default -> throw new IllegalStateException("value " + i + " is a " + r.get(i).type() + ", not a number");
        };
    }

    private static String str(CgtRecord r, int i) {
        if (i >= r.size()) {
            throw new IllegalStateException("value " + i + " is missing");
        }
        return r.get(i).asString();
    }

    long count(CgtEntryType type) {
        return items.stream().filter(i -> i.type() == type).count();
    }
}
