package com.github.rnapoles.jgoldie.cgt;

import com.github.rnapoles.jgoldie.cgt.CgtTable.Act;
import com.github.rnapoles.jgoldie.cgt.CgtTable.CharSetRec;
import com.github.rnapoles.jgoldie.cgt.CgtTable.Counts;
import com.github.rnapoles.jgoldie.cgt.CgtTable.Dfa;
import com.github.rnapoles.jgoldie.cgt.CgtTable.Edge;
import com.github.rnapoles.jgoldie.cgt.CgtTable.Initial;
import com.github.rnapoles.jgoldie.cgt.CgtTable.Item;
import com.github.rnapoles.jgoldie.cgt.CgtTable.Lalr;
import com.github.rnapoles.jgoldie.cgt.CgtTable.Params;
import com.github.rnapoles.jgoldie.cgt.CgtTable.Rule;
import com.github.rnapoles.jgoldie.cgt.CgtTable.Sym;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Shows every record of a GOLD CGT file as a tree, checks the tables for consistency and compares two files.
 * Works on damaged files too: whatever could be read is shown, and the reason reading stopped is reported.
 */
public final class CgtInspector {

    /** What to show. */
    public enum Section { SUMMARY, PARAMETERS, SYMBOLS, TERMINALS, NONTERMINALS, RULES, DFA, LALR, FLAGS, CHECK }

    /**
     * @param sections which parts to show; empty means everything
     * @param state    with DFA / LALR: only this state, or -1
     */
    public record Settings(Set<Section> sections, boolean group, boolean raw, boolean resolve, boolean ascii,
                           boolean diffIndex, boolean full, boolean checkAll, int state, boolean showFilename) {
        public Settings {
            sections = Set.copyOf(sections);
        }

        public static Settings defaults() {
            return new Settings(Set.of(), false, false, true, false, false, false, false, -1, true);
        }

        public Settings withSections(Set<Section> value) {
            return new Settings(value, group, raw, resolve, ascii, diffIndex, full, checkAll, state, showFilename);
        }

        boolean wants(Section section) {
            if (sections.isEmpty()) {
                return true;
            }
            return sections.contains(section);
        }
    }

    /** The text to print and the exit code (0 = complete / identical, 1 = stopped early / different). */
    public record Result(String text, int exitCode) {}

    private static final int FINDINGS_PER_KIND = 25;
    private static final int CHARSET_WIDTH = 60;

    private CgtInspector() {}

    // ---- dump ----------------------------------------------------------------------------------

    public static Result inspect(byte[] bytes, String name, Settings settings) {
        CgtReader.Partial partial = CgtReader.readLenient(bytes);
        CgtTable table = new CgtTable(partial);
        Names names = new Names(table, settings);
        InspectNode root = new InspectNode(settings.showFilename() ? name : "CGT file");

        if (settings.wants(Section.SUMMARY)) {
            root.add(summary(table, partial));
        }
        List<Item> shown = table.items.stream().filter(i -> included(i, settings)).toList();
        if (settings.group()) {
            for (CgtEntryType type : GROUP_ORDER) {
                List<Item> ofType = shown.stream().filter(i -> i.type() == type).toList();
                if (!ofType.isEmpty()) {
                    InspectNode node = root.add(groupLabel(type, ofType.size()));
                    ofType.forEach(i -> node.add(itemNode(i, table, names, settings)));
                }
            }
        } else if (!shown.isEmpty()) {
            InspectNode node = root.add("Records (" + shown.size() + ")");
            shown.forEach(i -> node.add(itemNode(i, table, names, settings)));
        }
        if (settings.wants(Section.FLAGS)) {
            root.add(flags(table, names, settings));
        }
        if (settings.wants(Section.CHECK)) {
            root.add(check(table, settings));
        }
        if (!partial.complete()) {
            root.add("Parsing stopped early: " + partial.error());
        }
        return new Result(root.render(settings.ascii()), partial.complete() ? 0 : 1);
    }

    private static final List<CgtEntryType> GROUP_ORDER = List.of(CgtEntryType.PARAMETERS, CgtEntryType.TABLE_COUNTS,
            CgtEntryType.INITIAL_STATES, CgtEntryType.CHARACTER_SET, CgtEntryType.SYMBOLS, CgtEntryType.RULES,
            CgtEntryType.DFA_STATES, CgtEntryType.LALR_STATES);

    private static String groupLabel(CgtEntryType type, int count) {
        return switch (type) {
            case PARAMETERS -> "Parameters";
            case TABLE_COUNTS -> "Table counts";
            case INITIAL_STATES -> "Initial states";
            case CHARACTER_SET -> "Character sets (" + count + ")";
            case SYMBOLS -> "Symbols (" + count + ")";
            case RULES -> "Rules (" + count + ")";
            case DFA_STATES -> "DFA states (" + count + ")";
            case LALR_STATES -> "LALR states (" + count + ")";
        };
    }

    private static boolean included(Item item, Settings s) {
        boolean stateWanted = s.state() < 0 || (item.parsed() instanceof Dfa d && d.index() == s.state())
                || (item.parsed() instanceof Lalr l && l.index() == s.state());
        return switch (item.type()) {
            case PARAMETERS -> s.wants(Section.PARAMETERS);
            case TABLE_COUNTS, INITIAL_STATES -> s.wants(Section.SUMMARY) && s.state() < 0;
            case CHARACTER_SET -> s.wants(Section.DFA) && s.state() < 0;
            case SYMBOLS -> s.state() < 0 && (item.parsed() instanceof Sym sym ? symbolWanted(sym, s) : s.wants(Section.SYMBOLS));
            case RULES -> s.wants(Section.RULES) && s.state() < 0;
            case DFA_STATES -> s.wants(Section.DFA) && stateWanted;
            case LALR_STATES -> s.wants(Section.LALR) && stateWanted;
        };
    }

    private static InspectNode summary(CgtTable t, CgtReader.Partial partial) {
        InspectNode node = new InspectNode("Summary");
        node.add("Header: " + (partial.header().isEmpty() ? "(none)" : partial.header()));
        node.add("Records read: " + t.items.size());
        node.add("Status: " + (partial.complete() ? "whole file parsed" : "stopped early"));
        Counts c = t.counts;
        node.add(countLine("Symbols", t.count(CgtEntryType.SYMBOLS), c == null ? -1 : c.symbols()));
        node.add(countLine("Character sets", t.count(CgtEntryType.CHARACTER_SET), c == null ? -1 : c.charSets()));
        node.add(countLine("Rules", t.count(CgtEntryType.RULES), c == null ? -1 : c.rules()));
        node.add(countLine("DFA states", t.count(CgtEntryType.DFA_STATES), c == null ? -1 : c.dfaStates()));
        node.add(countLine("LALR states", t.count(CgtEntryType.LALR_STATES), c == null ? -1 : c.lalrStates()));
        return node;
    }

    private static String countLine(String label, long found, int declared) {
        return declared < 0 ? label + ": " + found + " (no table counts)"
                : declared == found ? label + ": " + found : label + ": " + found + " (declared " + declared + ")";
    }

    // ---- names ---------------------------------------------------------------------------------

    private static final class Names {
        final CgtTable t;
        final boolean resolve;
        final Map<Integer, Integer> ruleCountByHead = new TreeMap<>();

        Names(CgtTable t, Settings s) {
            this.t = t;
            this.resolve = s.resolve();
            t.rules.values().forEach(r -> ruleCountByHead.merge(r.head(), 1, Integer::sum));
        }

        String symbol(int index) {
            return symbol(index, resolve);
        }

        String symbol(int index, boolean named) {
            Sym s = t.symbols.get(index);
            if (!named) {
                return "#" + index;
            }
            if (s == null) {
                return "#" + index + " (undefined)";
            }
            return symbolText(s) + " (#" + index + ")";
        }

        static String symbolText(Sym s) {
            return s.type() == SymbolType.NON_TERMINAL.code() ? "<" + s.name() + ">" : "'" + s.name() + "'";
        }

        String bareSymbol(int index) {
            Sym s = t.symbols.get(index);
            return s == null ? "#" + index : s.type() == SymbolType.NON_TERMINAL.code() ? "<" + s.name() + ">" : s.name();
        }

        String ruleText(Rule r, boolean named) {
            StringBuilder sb = new StringBuilder();
            sb.append(named ? bareHead(r.head()) : "#" + r.head()).append(" ::=");
            for (int s : r.body()) {
                sb.append(' ').append(named ? bareSymbol(s) : "#" + s);
            }
            return sb.toString();
        }

        private String bareHead(int head) {
            return bareSymbol(head);
        }

        String charSet(int index, boolean full) {
            CharSetRec c = t.charSets.get(index);
            return c == null ? "#" + index + " (undefined)" : "#" + index + " " + ranges(c.chars(), full);
        }
    }

    // ---- character set text --------------------------------------------------------------------

    static String ranges(String chars, boolean full) {
        CharSet set = CharSet.of(chars);
        List<String> parts = new ArrayList<>();
        for (CharSet.Range r : set.ranges()) {
            parts.add(r.start() == r.end() ? quote(r.start()) : quote(r.start()) + (r.end() == r.start() + 1 ? ", " : "-") + quote(r.end()));
        }
        if (parts.isEmpty()) {
            return "(empty)";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            String next = (i == 0 ? "" : ", ") + parts.get(i);
            if (!full && sb.length() + next.length() > CHARSET_WIDTH && i > 0) {
                sb.append(", … (").append(parts.size() - i).append(" more ranges)");
                return sb.toString();
            }
            sb.append(next);
        }
        return sb.toString();
    }

    private static String quoteText(String text) {
        StringBuilder sb = new StringBuilder("\"");
        text.codePoints().forEach(cp -> sb.append(escape(cp).replace("\\'", "'").replace("\"", "\\\"")));
        return sb.append('"').toString();
    }

    private static String quote(int cp) {
        return "'" + escape(cp) + "'";
    }

    private static String escape(int cp) {
        return switch (cp) {
            case '\t' -> "\\t";
            case '\n' -> "\\n";
            case '\r' -> "\\r";
            case '\'' -> "\\'";
            case '\\' -> "\\\\";
            default -> cp < 0x20 || cp == 0x7F || cp > 0x7E ? (cp > 0xFFFF ? "\\u{%X}" : "\\u%04X").formatted(cp)
                    : new String(Character.toChars(cp));
        };
    }

    // ---- items ---------------------------------------------------------------------------------

    private static InspectNode itemNode(Item item, CgtTable t, Names n, Settings s) {
        InspectNode node = switch (item.parsed()) {
            case Params p -> parameters(p, n);
            case Counts c -> counts(c);
            case Initial i -> {
                InspectNode node1 = new InspectNode("Initial states");
                node1.add("DFA state: #" + i.dfa());
                node1.add("LALR state: #" + i.lalr());
                yield node1;
            }
            case CharSetRec c -> new InspectNode("Character set #" + c.index() + ": " + ranges(c.chars(), s.full())
                    + "  (" + c.chars().codePoints().distinct().count() + (c.chars().codePoints().distinct().count() == 1 ? " character)" : " characters)"));
            case Sym sym -> symbolNode(sym, n);
            case Rule r -> new InspectNode("Rule #" + r.index() + ": " + n.ruleText(r, s.resolve()));
            case Dfa d -> dfaNode(d, n, s);
            case Lalr l -> lalrNode(l, n, s);
            case null, default -> new InspectNode(item.type().displayName() + " (record #" + item.ordinal()
                    + ", values could not be decoded)");
        };
        if (s.raw()) {
            node.add("raw: " + rawValues(item.record()));
        }
        return node;
    }

    private static InspectNode parameters(Params p, Names n) {
        InspectNode node = new InspectNode("Parameters");
        node.add("Name: " + p.name());
        node.add("Version: " + p.version());
        node.add("Author: " + p.author());
        node.add("About: " + p.about());
        node.add("Case sensitive: " + p.caseSensitive());
        node.add("Start symbol: " + n.symbol(p.startSymbol()));
        return node;
    }

    private static InspectNode counts(Counts c) {
        InspectNode node = new InspectNode("Table counts");
        node.add("Symbols: " + c.symbols());
        node.add("Character sets: " + c.charSets());
        node.add("Rules: " + c.rules());
        node.add("DFA states: " + c.dfaStates());
        node.add("LALR states: " + c.lalrStates());
        return node;
    }

    private static InspectNode symbolNode(Sym sym, Names n) {
        String type = typeName(sym.type());
        String label = "Symbol #" + sym.index() + ": " + type + " " + Names.symbolText(sym);
        if (sym.type() == SymbolType.NON_TERMINAL.code()) {
            int rules = n.ruleCountByHead.getOrDefault(sym.index(), 0);
            label += " (" + rules + (rules == 1 ? " rule)" : " rules)");
        }
        return new InspectNode(label);
    }

    private static String typeName(int code) {
        try {
            return SymbolType.fromCode(code).displayName();
        } catch (IllegalArgumentException e) {
            return "UnknownType(" + code + ")";
        }
    }

    private static List<String> dfaLines(Dfa d, Names n, boolean named, boolean full) {
        List<String> lines = new ArrayList<>();
        for (Edge e : d.edges()) {
            lines.add(named ? "on set " + n.charSet(e.charSet(), full) + " → state #" + e.target()
                    : "on set #" + e.charSet() + " → state #" + e.target());
        }
        return lines;
    }

    private static InspectNode dfaNode(Dfa d, Names n, Settings s) {
        String label = "DFA state #" + d.index() + (d.accept() ? ": accepts " + n.symbol(d.symbol()) : "");
        InspectNode node = new InspectNode(label);
        dfaLines(d, n, s.resolve(), s.full()).forEach(node::add);
        return node;
    }

    private static String actionLine(Act a, Names n, boolean named) {
        String on = "on " + n.symbol(a.symbol(), named) + " → ";
        LalrActionType type = actionType(a.type());
        if (type == null) {
            return on + "unknown action " + a.type() + " (" + a.target() + ")";
        }
        return on + switch (type) {
            case SHIFT -> "shift to state #" + a.target();
            case GOTO -> "goto state #" + a.target();
            case ACCEPT -> "accept";
            case REDUCE -> {
                Rule r = n.t.rules.get(a.target());
                yield "reduce rule #" + a.target() + (named && r != null ? " " + n.ruleText(r, true) : "");
            }
        };
    }

    private static LalrActionType actionType(int code) {
        try {
            return LalrActionType.fromCode(code);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static InspectNode lalrNode(Lalr l, Names n, Settings s) {
        InspectNode node = new InspectNode("LALR state #" + l.index() + " (" + l.actions().size() + " actions)");
        l.actions().forEach(a -> node.add(actionLine(a, n, s.resolve())));
        return node;
    }

    private static String rawValues(CgtRecord r) {
        StringBuilder sb = new StringBuilder().append(r.type().code()).append(':');
        for (CgtValue v : r.values()) {
            sb.append(' ').append(switch (v) {
                case CgtValue.Empty e -> "Empty";
                case CgtValue.Byte b -> "Byte(" + b.value() + ")";
                case CgtValue.Bool b -> "Bool(" + b.value() + ")";
                case CgtValue.Int i -> "Int(" + i.value() + ")";
                case CgtValue.Str str -> "Str(\"" + str.value() + "\")";
            });
        }
        return sb.toString();
    }

    // ---- flags ---------------------------------------------------------------------------------

    private static InspectNode flags(CgtTable t, Names n, Settings s) {
        InspectNode root = new InspectNode("Flags");

        List<String> literals = new ArrayList<>();
        Map<Integer, String> single = singleLexemes(t);
        for (Map.Entry<Integer, String> e : new TreeMap<>(single).entrySet()) {
            literals.add(n.symbol(e.getKey(), true) + " = " + quoteText(e.getValue()));
        }
        InspectNode lex = root.add("Single-lexeme terminals (" + literals.size() + ")");
        literals.forEach(lex::add);

        List<Rule> rules = new ArrayList<>(new TreeMap<>(t.rules).values());
        List<Rule> trimmable = rules.stream().filter(r -> r.body().size() == 1 && isNonTerminal(t, r.body().get(0))).toList();
        List<Rule> empty = rules.stream().filter(r -> r.body().isEmpty()).toList();
        InspectNode simp = root.add("Rule simplification");
        InspectNode a = simp.add("Single non-terminal body, can be trimmed (" + trimmable.size() + ")");
        trimmable.forEach(r -> a.add("Rule #" + r.index() + ": " + n.ruleText(r, true)));
        InspectNode b = simp.add("Empty rules (" + empty.size() + ")");
        empty.forEach(r -> b.add("Rule #" + r.index() + ": " + n.ruleText(r, true)));
        return root;
    }

    private static boolean isNonTerminal(CgtTable t, int index) {
        Sym sym = t.symbols.get(index);
        return sym != null && sym.type() == SymbolType.NON_TERMINAL.code();
    }

    /** Terminals that can only ever match one fixed text (and that text), found by walking the DFA. */
    private static Map<Integer, String> singleLexemes(CgtTable t) {
        Map<Integer, Set<Integer>> next = new TreeMap<>();
        Set<Integer> multiTargets = new TreeSet<>();
        for (Dfa d : t.dfaStates.values()) {
            for (Edge e : d.edges()) {
                next.computeIfAbsent(d.index(), k -> new TreeSet<>()).add(e.target());
                CharSetRec c = t.charSets.get(e.charSet());
                if (c != null && c.chars().codePoints().distinct().count() != 1) {
                    multiTargets.add(e.target());
                }
            }
        }
        Set<Integer> unbounded = closure(next, multiTargets);
        for (int state : next.keySet()) {
            if (reaches(next, state, state)) {
                unbounded.addAll(closure(next, Set.of(state)));
            }
        }
        Set<Integer> multiSymbols = new TreeSet<>();
        for (int state : unbounded) {
            Dfa d = t.dfaStates.get(state);
            if (d != null && d.accept()) {
                multiSymbols.add(d.symbol());
            }
        }
        Map<Integer, Set<String>> texts = new TreeMap<>();
        Initial init = t.initial;
        if (init != null) {
            Deque<Object[]> todo = new ArrayDeque<>();
            todo.push(new Object[] {init.dfa(), ""});
            int budget = 100_000;
            while (!todo.isEmpty() && budget-- > 0) {
                Object[] cur = todo.pop();
                int state = (Integer) cur[0];
                String text = (String) cur[1];
                Dfa d = t.dfaStates.get(state);
                if (d == null || unbounded.contains(state)) {
                    continue;
                }
                if (d.accept()) {
                    texts.computeIfAbsent(d.symbol(), k -> new TreeSet<>()).add(text);
                }
                for (Edge e : d.edges()) {
                    CharSetRec c = t.charSets.get(e.charSet());
                    if (c != null && c.chars().codePoints().distinct().count() == 1) {
                        todo.push(new Object[] {e.target(), text + c.chars()});
                    }
                }
            }
        }
        Map<Integer, String> result = new TreeMap<>();
        for (Map.Entry<Integer, Set<String>> e : texts.entrySet()) {
            Sym sym = t.symbols.get(e.getKey());
            if (e.getValue().size() == 1 && !multiSymbols.contains(e.getKey())
                    && sym != null && sym.type() == SymbolType.TERMINAL.code()) {
                result.put(e.getKey(), e.getValue().iterator().next());
            }
        }
        return result;
    }

    private static Set<Integer> closure(Map<Integer, Set<Integer>> next, Set<Integer> from) {
        Set<Integer> seen = new TreeSet<>(from);
        Deque<Integer> todo = new ArrayDeque<>(from);
        while (!todo.isEmpty()) {
            for (int target : next.getOrDefault(todo.pop(), Set.of())) {
                if (seen.add(target)) {
                    todo.push(target);
                }
            }
        }
        return seen;
    }

    private static boolean reaches(Map<Integer, Set<Integer>> next, int from, int goal) {
        Set<Integer> seen = new TreeSet<>();
        Deque<Integer> todo = new ArrayDeque<>(next.getOrDefault(from, Set.of()));
        while (!todo.isEmpty()) {
            int s = todo.pop();
            if (s == goal) {
                return true;
            }
            if (seen.add(s)) {
                todo.addAll(next.getOrDefault(s, Set.of()));
            }
        }
        return false;
    }

    // ---- integrity check -----------------------------------------------------------------------

    private static InspectNode check(CgtTable t, Settings s) {
        Map<String, List<String>> findings = new LinkedHashMap<>();
        t.problems.forEach(p -> add(findings, p[0], p[1]));
        checkPresence(t, findings);
        checkCounts(t, findings);
        checkIndices(t, findings);
        checkReferences(t, findings);
        checkSymbols(t, findings);

        int total = findings.values().stream().mapToInt(List::size).sum();
        InspectNode node = new InspectNode(total == 0 ? "Integrity check: no problems found"
                : "Integrity check: " + total + (total == 1 ? " problem" : " problems"));
        for (Map.Entry<String, List<String>> e : findings.entrySet()) {
            List<String> list = e.getValue();
            InspectNode kind = node.add(e.getKey() + " (" + list.size() + ")");
            int limit = s.checkAll() ? list.size() : Math.min(list.size(), FINDINGS_PER_KIND);
            list.subList(0, limit).forEach(kind::add);
            if (limit < list.size()) {
                kind.add("… " + (list.size() - limit) + " more (use --check-all to list every finding)");
            }
        }
        return node;
    }

    private static void add(Map<String, List<String>> findings, String kind, String message) {
        findings.computeIfAbsent(kind, k -> new ArrayList<>()).add(message);
    }

    private static void checkPresence(CgtTable t, Map<String, List<String>> f) {
        for (CgtEntryType type : new CgtEntryType[] {CgtEntryType.PARAMETERS, CgtEntryType.TABLE_COUNTS,
                CgtEntryType.INITIAL_STATES}) {
            long n = t.count(type);
            if (n == 0) {
                add(f, "Missing record", type.displayName() + " record is missing");
            } else if (n > 1) {
                add(f, "Duplicate record", type.displayName() + " appears " + n + " times");
            }
        }
    }

    private static void checkCounts(CgtTable t, Map<String, List<String>> f) {
        if (t.counts == null) {
            return;
        }
        compareCount(f, "Symbols", t.count(CgtEntryType.SYMBOLS), t.counts.symbols());
        compareCount(f, "Character sets", t.count(CgtEntryType.CHARACTER_SET), t.counts.charSets());
        compareCount(f, "Rules", t.count(CgtEntryType.RULES), t.counts.rules());
        compareCount(f, "DFA states", t.count(CgtEntryType.DFA_STATES), t.counts.dfaStates());
        compareCount(f, "LALR states", t.count(CgtEntryType.LALR_STATES), t.counts.lalrStates());
    }

    private static void compareCount(Map<String, List<String>> f, String what, long found, int declared) {
        if (found != declared) {
            add(f, "Count mismatch", what + ": " + found + " records found, TableCounts declares " + declared);
        }
    }

    private static void checkIndices(CgtTable t, Map<String, List<String>> f) {
        if (t.counts == null) {
            return;
        }
        indices(t, f, CgtEntryType.SYMBOLS, "Symbol", t.counts.symbols());
        indices(t, f, CgtEntryType.CHARACTER_SET, "Character set", t.counts.charSets());
        indices(t, f, CgtEntryType.RULES, "Rule", t.counts.rules());
        indices(t, f, CgtEntryType.DFA_STATES, "DFA state", t.counts.dfaStates());
        indices(t, f, CgtEntryType.LALR_STATES, "LALR state", t.counts.lalrStates());
    }

    private static int indexOf(Object parsed) {
        return switch (parsed) {
            case Sym x -> x.index();
            case CharSetRec x -> x.index();
            case Rule x -> x.index();
            case Dfa x -> x.index();
            case Lalr x -> x.index();
            case null, default -> -1;
        };
    }

    private static void indices(CgtTable t, Map<String, List<String>> f, CgtEntryType type, String what, int declared) {
        Set<Integer> seen = new TreeSet<>();
        for (Item item : t.items) {
            if (item.type() != type || item.parsed() == null) {
                continue;
            }
            int index = indexOf(item.parsed());
            if (index < 0 || index >= declared) {
                add(f, "Index out of range", what + " #" + index + " is outside 0.." + (declared - 1));
            }
            if (!seen.add(index)) {
                add(f, "Duplicate index", what + " #" + index + " is defined more than once");
            }
        }
        for (int i = 0; i < declared; i++) {
            if (!seen.contains(i)) {
                add(f, "Missing entry", what + " #" + i + " is declared but absent");
            }
        }
    }

    private static void checkReferences(CgtTable t, Map<String, List<String>> f) {
        String kind = "Dangling index";
        if (t.params != null && !t.symbols.containsKey(t.params.startSymbol())) {
            add(f, kind, "Start symbol #" + t.params.startSymbol() + " does not exist");
        }
        if (t.initial != null) {
            if (!t.dfaStates.containsKey(t.initial.dfa())) {
                add(f, kind, "Initial DFA state #" + t.initial.dfa() + " does not exist");
            }
            if (!t.lalrStates.containsKey(t.initial.lalr())) {
                add(f, kind, "Initial LALR state #" + t.initial.lalr() + " does not exist");
            }
        }
        for (Rule r : new TreeMap<>(t.rules).values()) {
            if (!t.symbols.containsKey(r.head())) {
                add(f, kind, "Rule #" + r.index() + ": head symbol #" + r.head() + " does not exist");
            }
            for (int s : r.body()) {
                if (!t.symbols.containsKey(s)) {
                    add(f, kind, "Rule #" + r.index() + ": symbol #" + s + " does not exist");
                }
            }
        }
        for (Dfa d : new TreeMap<>(t.dfaStates).values()) {
            if (d.accept() && !t.symbols.containsKey(d.symbol())) {
                add(f, kind, "DFA state #" + d.index() + ": accept symbol #" + d.symbol() + " does not exist");
            }
            for (Edge e : d.edges()) {
                if (!t.charSets.containsKey(e.charSet())) {
                    add(f, kind, "DFA state #" + d.index() + ": character set #" + e.charSet() + " does not exist");
                }
                if (!t.dfaStates.containsKey(e.target())) {
                    add(f, kind, "DFA state #" + d.index() + ": target state #" + e.target() + " does not exist");
                }
            }
        }
        for (Lalr l : new TreeMap<>(t.lalrStates).values()) {
            for (Act a : l.actions()) {
                String where = "LALR state #" + l.index() + ": ";
                if (!t.symbols.containsKey(a.symbol())) {
                    add(f, kind, where + "symbol #" + a.symbol() + " does not exist");
                }
                LalrActionType type = actionType(a.type());
                if (type == null) {
                    add(f, "Invalid value", where + "unknown action type " + a.type());
                } else if (type == LalrActionType.REDUCE && !t.rules.containsKey(a.target())) {
                    add(f, kind, where + "reduced rule #" + a.target() + " does not exist");
                } else if ((type == LalrActionType.SHIFT || type == LalrActionType.GOTO)
                        && !t.lalrStates.containsKey(a.target())) {
                    add(f, kind, where + "target state #" + a.target() + " does not exist");
                }
            }
        }
    }

    private static void checkSymbols(CgtTable t, Map<String, List<String>> f) {
        long eof = t.symbols.values().stream().filter(s -> s.type() == SymbolType.EOF.code()).count();
        long error = t.symbols.values().stream().filter(s -> s.type() == SymbolType.ERROR.code()).count();
        if (!t.symbols.isEmpty()) {
            if (eof != 1) {
                add(f, "Special symbols", "Expected exactly one EOF symbol, found " + eof);
            }
            if (error != 1) {
                add(f, "Special symbols", "Expected exactly one Error symbol, found " + error);
            }
        }
        for (Sym s : new TreeMap<>(t.symbols).values()) {
            if (s.type() < 0 || s.type() > 7) {
                add(f, "Invalid value", "Symbol #" + s.index() + " has unknown type " + s.type());
            }
        }
        for (Rule r : new TreeMap<>(t.rules).values()) {
            if (t.symbols.containsKey(r.head()) && !isNonTerminal(t, r.head())) {
                add(f, "Wrong symbol kind", "Rule #" + r.index() + ": head " + t.symbols.get(r.head()).name()
                        + " is not a non-terminal");
            }
        }
        if (t.params != null && t.symbols.containsKey(t.params.startSymbol()) && !isNonTerminal(t, t.params.startSymbol())) {
            add(f, "Wrong symbol kind", "Start symbol is not a non-terminal");
        }
        for (Dfa d : new TreeMap<>(t.dfaStates).values()) {
            Sym accepted = t.symbols.get(d.symbol());
            if (d.accept() && accepted != null && accepted.type() == SymbolType.NON_TERMINAL.code()) {
                add(f, "Wrong symbol kind", "DFA state #" + d.index() + " accepts a non-terminal");
            }
        }
    }

    // ---- diff ----------------------------------------------------------------------------------

    private record Ent(String label, List<String> lines, Section section, int symbolType) {}

    /** Compares two CGT files and shows only the differences. */
    public static Result diff(byte[] a, String nameA, byte[] b, String nameB, Settings settings) {
        CgtReader.Partial pa = CgtReader.readLenient(a);
        CgtReader.Partial pb = CgtReader.readLenient(b);
        CgtTable ta = new CgtTable(pa);
        CgtTable tb = new CgtTable(pb);
        Settings s = settings.state() >= 0 && settings.sections().isEmpty()
                ? settings.withSections(EnumSet.of(Section.DFA, Section.LALR)) : settings;

        InspectNode root = new InspectNode(settings.showFilename()
                ? "Differences: " + nameA + " (A) ↔ " + nameB + " (B)" : "Differences between A and B");
        if (!pa.complete()) {
            root.add("A stopped parsing early: " + pa.error());
        }
        if (!pb.complete()) {
            root.add("B stopped parsing early: " + pb.error());
        }
        boolean index = settings.diffIndex();
        Map<String, Ent> ea = entities(ta, index, s);
        Map<String, Ent> eb = entities(tb, index, s);

        Map<Section, InspectNode> sections = new LinkedHashMap<>();
        int differences = 0;
        Set<String> keys = new java.util.LinkedHashSet<>(ea.keySet());
        keys.addAll(eb.keySet());
        for (String key : keys) {
            Ent x = ea.get(key);
            Ent y = eb.get(key);
            InspectNode node = null;
            if (x == null) {
                node = new InspectNode("[+] " + y.label());
                for (String l : y.lines()) {
                    node.add(l);
                }
            } else if (y == null) {
                node = new InspectNode("[-] " + x.label());
                for (String l : x.lines()) {
                    node.add(l);
                }
            } else if (!x.lines().equals(y.lines()) || !x.label().equals(y.label())) {
                node = new InspectNode("[~] " + (x.label().equals(y.label()) ? x.label() : x.label() + "  →  " + y.label()));
                List<String> onlyA = new ArrayList<>(x.lines());
                List<String> onlyB = new ArrayList<>(y.lines());
                for (String line : new ArrayList<>(onlyA)) {
                    if (onlyB.remove(line)) {
                        onlyA.remove(line);
                    }
                }
                if (onlyA.isEmpty() && onlyB.isEmpty() && x.label().equals(y.label())) {
                    node.add("same entries, in a different order");
                }
                for (String l : onlyA) {
                    node.add("- " + l);
                }
                for (String l : onlyB) {
                    node.add("+ " + l);
                }
            }
            if (node != null) {
                differences++;
                Section sec = (x != null ? x : y).section();
                sections.computeIfAbsent(sec, k -> new InspectNode(sectionTitle(k))).add(node);
            }
        }
        for (Section sec : DIFF_ORDER) {
            InspectNode node = sections.get(sec);
            if (node != null) {
                root.add(new InspectNode(node.label + " (" + node.children.size() + ")")).children.addAll(node.children);
            }
        }
        if (differences == 0) {
            root.add("No differences");
        }
        boolean clean = differences == 0 && pa.complete() && pb.complete();
        return new Result(root.render(settings.ascii()), clean ? 0 : 1);
    }

    private static final List<Section> DIFF_ORDER = List.of(Section.PARAMETERS, Section.SUMMARY, Section.DFA,
            Section.SYMBOLS, Section.RULES, Section.LALR);

    private static String sectionTitle(Section s) {
        return switch (s) {
            case PARAMETERS -> "Parameters";
            case SUMMARY -> "Table counts and initial states";
            case DFA -> "Character sets and DFA states";
            case SYMBOLS -> "Symbols";
            case RULES -> "Rules";
            case LALR -> "LALR states";
            default -> s.name();
        };
    }

    private static Map<String, Ent> entities(CgtTable t, boolean byIndex, Settings s) {
        Map<String, Ent> out = new LinkedHashMap<>();
        Names n = new Names(t, new Settings(Set.of(), false, false, true, false, false, true, false, -1, true));
        Names bare = new Names(t, new Settings(Set.of(), false, false, false, false, false, true, false, -1, true));
        if (t.params != null && s.wants(Section.PARAMETERS)) {
            Params p = t.params;
            put(out, "param:Name", new Ent("Name", List.of(p.name()), Section.PARAMETERS, -1));
            put(out, "param:Version", new Ent("Version", List.of(p.version()), Section.PARAMETERS, -1));
            put(out, "param:Author", new Ent("Author", List.of(p.author()), Section.PARAMETERS, -1));
            put(out, "param:About", new Ent("About", List.of(p.about()), Section.PARAMETERS, -1));
            put(out, "param:Case", new Ent("Case sensitive", List.of("" + p.caseSensitive()), Section.PARAMETERS, -1));
            put(out, "param:Start", new Ent("Start symbol", List.of(byIndex ? "#" + p.startSymbol() : n.bareSymbol(p.startSymbol())),
                    Section.PARAMETERS, -1));
        }
        if (s.wants(Section.SUMMARY) && s.state() < 0) {
            if (t.counts != null) {
                Counts c = t.counts;
                put(out, "count:symbols", new Ent("Symbol count", List.of("" + c.symbols()), Section.SUMMARY, -1));
                put(out, "count:charsets", new Ent("Character set count", List.of("" + c.charSets()), Section.SUMMARY, -1));
                put(out, "count:rules", new Ent("Rule count", List.of("" + c.rules()), Section.SUMMARY, -1));
                put(out, "count:dfa", new Ent("DFA state count", List.of("" + c.dfaStates()), Section.SUMMARY, -1));
                put(out, "count:lalr", new Ent("LALR state count", List.of("" + c.lalrStates()), Section.SUMMARY, -1));
            }
            if (t.initial != null) {
                put(out, "init:dfa", new Ent("Initial DFA state", List.of("#" + t.initial.dfa()), Section.SUMMARY, -1));
                put(out, "init:lalr", new Ent("Initial LALR state", List.of("#" + t.initial.lalr()), Section.SUMMARY, -1));
            }
        }
        boolean wholeTables = s.state() < 0;
        if (s.wants(Section.DFA) && wholeTables) {
            for (Item item : t.items) {
                if (item.parsed() instanceof CharSetRec c) {
                    String text = ranges(c.chars(), true);
                    if (byIndex) {
                        put(out, "cs#" + c.index(), new Ent("Character set #" + c.index(), List.of("characters: " + text),
                                Section.DFA, -1));
                    } else {
                        put(out, "cs:" + text, new Ent("Character set " + text, List.of("index: " + c.index()), Section.DFA, -1));
                    }
                }
            }
        }
        for (Item item : t.items) {
            switch (item.parsed()) {
                case Sym sym when wholeTables && symbolWanted(sym, s) -> {
                    if (byIndex) {
                        put(out, "sym#" + sym.index(), new Ent("Symbol #" + sym.index(),
                                List.of("name: " + sym.name(), "type: " + typeName(sym.type())), Section.SYMBOLS, sym.type()));
                    } else {
                        put(out, "sym:" + sym.type() + ":" + sym.name(), new Ent(
                                "Symbol " + typeName(sym.type()) + " " + Names.symbolText(sym),
                                List.of("index: " + sym.index()), Section.SYMBOLS, sym.type()));
                    }
                }
                case Rule r when wholeTables && s.wants(Section.RULES) -> {
                    if (byIndex) {
                        put(out, "rule#" + r.index(), new Ent("Rule #" + r.index(), List.of(bare.ruleText(r, false)),
                                Section.RULES, -1));
                    } else {
                        String text = n.ruleText(r, true);
                        put(out, "rule:" + text, new Ent("Rule " + text, List.of("index: " + r.index()), Section.RULES, -1));
                    }
                }
                case Dfa d when s.wants(Section.DFA) && (s.state() < 0 || s.state() == d.index()) -> {
                    List<String> lines = new ArrayList<>();
                    lines.add(d.accept() ? "accepts " + (byIndex ? "#" + d.symbol() : n.bareSymbol(d.symbol())) : "does not accept");
                    lines.addAll(dfaLines(d, byIndex ? bare : n, !byIndex, true));
                    put(out, "dfa#" + d.index(), new Ent("DFA state #" + d.index(), lines, Section.DFA, -1));
                }
                case Lalr l when s.wants(Section.LALR) && (s.state() < 0 || s.state() == l.index()) -> {
                    List<String> lines = new ArrayList<>();
                    for (Act a : l.actions()) {
                        lines.add(byIndex ? actionLine(a, bare, false) : actionLine(a, n, true).replaceAll(" \\(#\\d+\\)", ""));
                    }
                    put(out, "lalr#" + l.index(), new Ent("LALR state #" + l.index(), lines, Section.LALR, -1));
                }
                case null, default -> { }
            }
        }
        return out;
    }

    private static boolean symbolWanted(Sym sym, Settings s) {
        if (s.sections().isEmpty() || s.sections().contains(Section.SYMBOLS)) {
            return true;
        }
        return sym.type() == SymbolType.NON_TERMINAL.code() ? s.wants(Section.NONTERMINALS) : s.wants(Section.TERMINALS);
    }

    private static void put(Map<String, Ent> map, String key, Ent ent) {
        String k = key;
        for (int n = 2; map.containsKey(k); n++) {
            k = key + "~" + n;
        }
        map.put(k, ent);
    }
}
