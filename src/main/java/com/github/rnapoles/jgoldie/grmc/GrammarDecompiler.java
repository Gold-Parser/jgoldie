package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.grmc.ast.BuiltinCharSets;
import com.github.rnapoles.jgoldie.grmc.ast.NameTable;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Rebuilds a GOLD grammar (.grm) from a compiled language. The compiled tables keep the rules and the lexer's
 * DFA but not the grammar's text, so the terminals' regular expressions are derived from the DFA (state
 * elimination); character sets get names of the decompiler's own choosing, and comments and layout are gone.
 * Compiling the result gives a language that scans and parses the same way as the original.
 */
public final class GrammarDecompiler {

    /** The grammar text and what could not be rebuilt faithfully. */
    public record Result(String text, List<String> warnings) {}

    private static final int MAX_REGEX_SIZE = 200_000;

    private final Language lang;
    private final boolean comments;
    private final List<String> warnings = new ArrayList<>();
    private final int n;
    private final List<Map<Integer, CharSet>> signatures = new ArrayList<>();

    private GrammarDecompiler(Language lang, boolean comments) {
        this.lang = lang;
        this.comments = comments;
        this.n = lang.dfaStates().size();
        for (DfaState state : lang.dfaStates()) {
            Map<Integer, CharSet> byTarget = new TreeMap<>();
            for (DfaEdge edge : state.edges()) {
                byTarget.merge(edge.targetStateIndex(), norm(lang.charSet(edge.charSetIndex())), CharSet::union);
            }
            signatures.add(byTarget);
        }
    }

    /**
     * In a case-insensitive grammar a set that has both cases of a letter is taken as its lower-case letters
     * only ({Letter} is then a-z), as GOLD stores them.
     */
    private CharSet norm(CharSet set) {
        if (lang.caseSensitive()) {
            return set;
        }
        return CharSet.ofCodePoints(java.util.Arrays.stream(set.toCodePoints())
                .filter(cp -> !(Character.isUpperCase(cp) && Character.toLowerCase(cp) != cp
                        && set.matches(Character.toLowerCase(cp)))).toArray());
    }

    public static Result decompile(Language language, String sourceName, boolean comments) {
        GrammarDecompiler d = new GrammarDecompiler(language, comments);
        String text = d.run(sourceName);
        return new Result(text, List.copyOf(d.warnings));
    }

    // ---- regular expressions ---------------------------------------------------------------------

    /** A regular expression; {@code key} is a canonical text used for equality and as a size measure. */
    private abstract static class Re {
        final String key;

        Re(String key) {
            this.key = key;
        }

        @Override public boolean equals(Object o) { return o instanceof Re r && r.key.equals(key); }
        @Override public int hashCode() { return key.hashCode(); }
    }

    private static final class Eps extends Re {
        Eps() { super("e"); }
    }

    private static final class Chars extends Re {
        final CharSet set;

        Chars(CharSet set) {
            super(keyOf(set));
            this.set = set;
        }

        static String keyOf(CharSet set) {
            StringBuilder sb = new StringBuilder("c");
            for (CharSet.Range r : set.ranges()) {
                sb.append(r.start()).append('-').append(r.end()).append(',');
            }
            return sb.toString();
        }
    }

    private static final class Cat extends Re {
        final List<Re> parts;

        Cat(List<Re> parts) {
            super(join("cat", parts));
            this.parts = parts;
        }
    }

    private static final class Alt extends Re {
        final List<Re> parts;

        Alt(List<Re> parts) {
            super(join("alt", parts));
            this.parts = parts;
        }
    }

    private static final class Rep extends Re {
        final Re inner;
        final char kind; // '*', '+', '?'

        Rep(Re inner, char kind) {
            super(kind + "(" + inner.key + ")");
            this.inner = inner;
            this.kind = kind;
        }
    }

    private static String join(String tag, List<Re> parts) {
        StringBuilder sb = new StringBuilder(tag).append('(');
        for (Re p : parts) {
            sb.append(p.key).append(';');
        }
        return sb.append(')').toString();
    }

    private static final Re EPS = new Eps();

    private static Re alt(Re a, Re b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        List<Re> flat = new ArrayList<>();
        addAlt(flat, a);
        addAlt(flat, b);
        return alternatives(flat, true);
    }

    /** Builds the alternation of the given parts, tidied up; with {@code factor} common beginnings and ends are merged. */
    private static Re alternatives(List<Re> flat, boolean factor) {
        boolean optional = false;
        List<Re> unique = new ArrayList<>();
        CharSet union = null;
        int unionAt = -1;
        List<Re> expanded = new ArrayList<>();
        for (Re r : flat) { // x? | y is (x | y)?
            if (r instanceof Rep rep && rep.kind == '?') {
                optional = true;
                addAlt(expanded, rep.inner);
            } else {
                expanded.add(r);
            }
        }
        for (Re r : expanded) {
            if (r instanceof Eps) {
                optional = true;
            } else if (r instanceof Chars c) {
                union = union == null ? c.set : union.union(c.set);
                if (unionAt < 0) {
                    unionAt = unique.size();
                    unique.add(r);
                }
            } else if (!unique.contains(r)) {
                unique.add(r);
            }
        }
        if (unionAt >= 0) {
            unique.set(unionAt, new Chars(union));
        }
        if (factor && unique.size() >= 2 && unique.size() <= 48) {
            for (int round = 0; round < 4; round++) {
                String before = join("alt", unique);
                unique = factorEnds(factorBeginnings(unique));
                if (before.equals(join("alt", unique))) {
                    break;
                }
            }
        }
        Re core = unique.isEmpty() ? EPS : unique.size() == 1 ? unique.get(0) : new Alt(unique);
        if (!optional || core instanceof Eps) {
            return core;
        }
        if (core instanceof Rep rep) {
            return rep.kind == '+' ? new Rep(rep.inner, '*') : core;
        }
        return new Rep(core, '?');
    }

    private static List<Re> sequence(Re r) {
        return r instanceof Cat c ? c.parts : r instanceof Eps ? List.of() : List.of(r);
    }

    private static Re catOf(List<Re> parts) {
        return cat(parts.toArray(new Re[0]));
    }

    /** {@code a b | a c} becomes {@code a (b | c)}. */
    private static List<Re> factorBeginnings(List<Re> alts) {
        Map<String, List<Re>> groups = new LinkedHashMap<>();
        for (Re r : alts) {
            List<Re> s = sequence(r);
            groups.computeIfAbsent(s.isEmpty() ? "" : s.get(0).key, k -> new ArrayList<>()).add(r);
        }
        List<Re> out = new ArrayList<>();
        for (List<Re> group : groups.values()) {
            if (group.size() == 1 || sequence(group.get(0)).isEmpty()) {
                out.addAll(group);
                continue;
            }
            Re head = sequence(group.get(0)).get(0);
            List<Re> rests = new ArrayList<>();
            for (Re r : group) {
                List<Re> s = sequence(r);
                rests.add(catOf(s.subList(1, s.size())));
            }
            out.add(cat(head, alternatives(rests, true)));
        }
        return out;
    }

    /** {@code b x | c x} becomes {@code (b | c) x}. */
    private static List<Re> factorEnds(List<Re> alts) {
        Map<String, List<Re>> groups = new LinkedHashMap<>();
        for (Re r : alts) {
            List<Re> s = sequence(r);
            groups.computeIfAbsent(s.isEmpty() ? "" : s.get(s.size() - 1).key, k -> new ArrayList<>()).add(r);
        }
        List<Re> out = new ArrayList<>();
        for (List<Re> group : groups.values()) {
            if (group.size() == 1 || sequence(group.get(0)).isEmpty()) {
                out.addAll(group);
                continue;
            }
            List<Re> first = sequence(group.get(0));
            Re last = first.get(first.size() - 1);
            List<Re> heads = new ArrayList<>();
            for (Re r : group) {
                List<Re> s = sequence(r);
                heads.add(catOf(s.subList(0, s.size() - 1)));
            }
            out.add(cat(alternatives(heads, true), last));
        }
        return out;
    }

    private static void addAlt(List<Re> out, Re r) {
        if (r instanceof Alt a) {
            out.addAll(a.parts);
        } else {
            out.add(r);
        }
    }

    private static Re cat(Re... items) {
        List<Re> flat = new ArrayList<>();
        for (Re r : items) {
            if (r instanceof Cat c) {
                flat.addAll(c.parts);
            } else if (!(r instanceof Eps)) {
                flat.add(r);
            }
        }
        List<Re> out = new ArrayList<>();
        for (Re r : flat) {
            int last = out.size() - 1;
            if (last >= 0 && r instanceof Rep rep && rep.kind == '*' && rep.inner.equals(out.get(last))) {
                out.set(last, new Rep(rep.inner, '+'));
            } else if (last >= 0 && out.get(last) instanceof Rep prev && prev.kind == '*' && prev.inner.equals(r)) {
                out.set(last, new Rep(r, '+'));
            } else {
                out.add(r);
            }
        }
        return out.isEmpty() ? EPS : out.size() == 1 ? out.get(0) : new Cat(out);
    }

    private static Re star(Re r) {
        if (r instanceof Eps) {
            return r;
        }
        if (r instanceof Rep rep) {
            return rep.kind == '*' ? r : new Rep(rep.inner, '*');
        }
        return new Rep(r, '*');
    }

    /** The DFA restricted to useful states and merged into equivalent classes, for one set of accepting states. */
    private record Quotient(int[] classOf, int classes, List<Map<Integer, CharSet>> edges, int start, Set<Integer> accepting) {}

    private Quotient minimize(Set<Integer> accepts) {
        int init = lang.initialDfaState();
        boolean[] forward = new boolean[n];
        Deque<Integer> todo = new ArrayDeque<>(List.of(init));
        forward[init] = true;
        while (!todo.isEmpty()) {
            for (int t : signatures.get(todo.pop()).keySet()) {
                if (!forward[t]) {
                    forward[t] = true;
                    todo.push(t);
                }
            }
        }
        List<List<Integer>> reverse = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            reverse.add(new ArrayList<>());
        }
        for (int s = 0; s < n; s++) {
            for (int t : signatures.get(s).keySet()) {
                reverse.get(t).add(s);
            }
        }
        boolean[] back = new boolean[n];
        for (int a : accepts) {
            back[a] = true;
            todo.push(a);
        }
        while (!todo.isEmpty()) {
            for (int p : reverse.get(todo.pop())) {
                if (!back[p]) {
                    back[p] = true;
                    todo.push(p);
                }
            }
        }
        if (!back[init]) {
            return null;
        }
        int[] cls = new int[n];
        java.util.Arrays.fill(cls, -1);
        int count = 0;
        for (int s = 0; s < n; s++) {
            if (forward[s] && back[s]) {
                cls[s] = accepts.contains(s) ? 1 : 0;
            }
        }
        int previous = -1;
        while (true) {
            Map<String, Integer> ids = new HashMap<>();
            int[] next = new int[n];
            java.util.Arrays.fill(next, -1);
            for (int s = 0; s < n; s++) {
                if (cls[s] < 0) {
                    continue;
                }
                Map<Integer, CharSet> merged = new TreeMap<>();
                for (Map.Entry<Integer, CharSet> e : signatures.get(s).entrySet()) {
                    if (cls[e.getKey()] >= 0) {
                        merged.merge(cls[e.getKey()], e.getValue(), CharSet::union);
                    }
                }
                StringBuilder key = new StringBuilder().append(cls[s]).append('|');
                merged.forEach((c, set) -> key.append(c).append('=').append(Chars.keyOf(set)).append(';'));
                next[s] = ids.computeIfAbsent(key.toString(), k -> ids.size());
            }
            cls = next;
            count = ids.size();
            if (count == previous) {
                break;
            }
            previous = count;
        }
        List<Map<Integer, CharSet>> edges = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            edges.add(new TreeMap<>());
        }
        Set<Integer> accepting = new TreeSet<>();
        for (int s = 0; s < n; s++) {
            if (cls[s] < 0) {
                continue;
            }
            if (accepts.contains(s)) {
                accepting.add(cls[s]);
            }
            for (Map.Entry<Integer, CharSet> e : signatures.get(s).entrySet()) {
                if (cls[e.getKey()] >= 0) {
                    edges.get(cls[s]).merge(cls[e.getKey()], e.getValue(), CharSet::union);
                }
            }
        }
        return new Quotient(cls, count, edges, cls[init], accepting);
    }

    /** The language of the DFA when exactly the given states accept; null if it is empty or too complex. */
    private Re regexFor(Set<Integer> accepts, String label) {
        Quotient q = minimize(accepts);
        if (q == null) {
            return null;
        }
        int count = q.classes();
        int start = count;
        int fin = count + 1;
        Re[][] m = new Re[count + 2][count + 2];
        m[start][q.start()] = EPS;
        for (int a : q.accepting()) {
            m[a][fin] = alt(m[a][fin], EPS);
        }
        for (int s = 0; s < count; s++) {
            for (Map.Entry<Integer, CharSet> e : q.edges().get(s).entrySet()) {
                m[s][e.getKey()] = alt(m[s][e.getKey()], new Chars(e.getValue()));
            }
        }
        Set<Integer> alive = new TreeSet<>();
        for (int i = 0; i < count; i++) {
            alive.add(i);
        }
        while (!alive.isEmpty()) {
            int best = -1;
            long bestCost = Long.MAX_VALUE;
            for (int c : alive) {
                long in = 0;
                long out = 0;
                for (int p : alive) {
                    if (p != c && m[p][c] != null) {
                        in++;
                    }
                    if (p != c && m[c][p] != null) {
                        out++;
                    }
                }
                in += m[start][c] != null ? 1 : 0;
                out += m[c][fin] != null ? 1 : 0;
                if (in * out < bestCost) {
                    bestCost = in * out;
                    best = c;
                }
            }
            int c = best;
            Re loop = m[c][c] == null ? EPS : star(m[c][c]);
            List<Integer> sources = new ArrayList<>(alive);
            sources.add(start);
            List<Integer> targets = new ArrayList<>(alive);
            targets.add(fin);
            for (int p : sources) {
                if (p == c || m[p][c] == null) {
                    continue;
                }
                for (int s : targets) {
                    if (s == c || m[c][s] == null) {
                        continue;
                    }
                    Re via = cat(m[p][c], loop, m[c][s]);
                    if (via.key.length() > MAX_REGEX_SIZE) {
                        warnings.add("Terminal " + label + ": its pattern is too complex to rebuild");
                        return null;
                    }
                    m[p][s] = alt(m[p][s], via);
                }
            }
            alive.remove(c);
            for (int i = 0; i < count + 2; i++) {
                m[i][c] = null;
                m[c][i] = null;
            }
        }
        return m[start][fin];
    }

    // ---- main flow -------------------------------------------------------------------------------

    private record Terminal(Symbol symbol, Re regex, String literal, String declName, String refName, boolean implicit) {}

    private final Map<Integer, Terminal> terminals = new TreeMap<>();
    private final Map<Integer, String> virtualRefs = new HashMap<>();
    private final Map<CharSet, String> setNames = new LinkedHashMap<>();
    private final Set<String> usedSetNames = new HashSet<>();
    private final Map<CharSet, CharSet> definitions = new LinkedHashMap<>();
    private NameTable<CharSet> builtins;

    private String run(String sourceName) {
        builtins = BuiltinCharSets.createTable();
        if (!lang.caseSensitive()) {
            NameTable<CharSet> lowered = new NameTable<>();
            for (NameTable.Entry<CharSet> e : builtins.entries()) {
                lowered.put(e.name(), norm(e.value()));
            }
            builtins = lowered;
        }
        Map<Integer, Set<Integer>> acceptStates = new TreeMap<>();
        for (int s = 0; s < n; s++) {
            DfaState state = lang.dfaState(s);
            if (state.accept()) {
                acceptStates.computeIfAbsent(state.acceptSymbolIndex(), k -> new TreeSet<>()).add(s);
            }
        }
        List<Symbol> virtual = new ArrayList<>();
        Set<Integer> referenced = new HashSet<>();
        for (Rule r : lang.rules()) {
            referenced.addAll(r.subSymbolIndices());
        }

        // pass 1: each terminal's pattern as the DFA stands (a terminal no state accepts is a virtual one)
        Map<Integer, Re> plain = new TreeMap<>();
        for (Symbol sym : lang.symbols()) {
            if (sym.type() == SymbolType.TERMINAL && !acceptStates.containsKey(sym.id())) {
                virtual.add(sym);
            } else if (isLexical(sym)) {
                Set<Integer> accepts = acceptStates.get(sym.id());
                Re re = accepts == null ? null : regexFor(accepts, sym.name());
                if (re == null) {
                    if (accepts == null || !warnings.stream().anyMatch(w -> w.startsWith("Terminal " + sym.name() + ":"))) {
                        warnings.add("Terminal " + sym.name() + " is never accepted by the lexer, so it cannot be rebuilt"
                                + (referenced.contains(sym.id()) ? " (the rules that use it will not compile)" : ""));
                    }
                } else {
                    plain.put(sym.id(), re);
                }
            }
        }
        // pass 2: a pattern such as an identifier also matches the keywords the DFA hands to other terminals
        Set<Integer> keywordLike = new HashSet<>();
        Map<Integer, String> literals = new HashMap<>();
        for (Map.Entry<Integer, Re> e : plain.entrySet()) {
            String text = literalText(e.getValue());
            if (text != null && lang.symbol(e.getKey()).type() == SymbolType.TERMINAL) {
                keywordLike.add(e.getKey());
                literals.put(e.getKey(), text);
            }
        }
        Map<Integer, Re> finalRe = new TreeMap<>(plain);
        for (int id : plain.keySet()) {
            if (keywordLike.contains(id) || lang.symbol(id).type() != SymbolType.TERMINAL) {
                continue;
            }
            Set<Integer> own = acceptStates.get(id);
            // keyword states entered after a prefix that the pattern itself accepts (i, then if)
            Set<Integer> after = new TreeSet<>();
            Deque<Integer> todo = new ArrayDeque<>(own);
            while (!todo.isEmpty()) {
                for (int t2 : signatures.get(todo.pop()).keySet()) {
                    if (after.add(t2)) {
                        todo.push(t2);
                    }
                }
            }
            Set<Integer> candidates = new TreeSet<>();
            for (int kw : keywordLike) {
                for (int s : acceptStates.getOrDefault(kw, Set.of())) {
                    if (after.contains(s)) {
                        candidates.add(s);
                    }
                }
            }
            if (candidates.isEmpty()) {
                continue;
            }
            Set<Integer> all = new TreeSet<>(own);
            all.addAll(candidates);
            Quotient q = minimize(all);
            Set<Integer> merged = new TreeSet<>(own);
            for (int s : candidates) {
                int c = q.classOf()[s];
                if (own.stream().anyMatch(u -> q.classOf()[u] == c)) {
                    merged.add(s);
                }
            }
            if (merged.size() > own.size()) {
                Re re = regexFor(merged, lang.symbol(id).name());
                if (re != null) {
                    finalRe.put(id, re);
                }
            }
        }

        // names
        Set<String> usedNames = new HashSet<>();
        for (Symbol sym : lang.symbols()) {
            if (sym.type() == SymbolType.NON_TERMINAL) {
                usedNames.add(sym.name().toLowerCase(Locale.ROOT));
            }
        }
        for (Map.Entry<Integer, Re> e : finalRe.entrySet()) {
            Symbol sym = lang.symbol(e.getKey());
            String literal = literals.get(e.getKey());
            boolean implicit = literal != null && referenced.contains(sym.id()) && isSafeLiteral(sym.name())
                    && sameName(sym.name(), literal);
            if (implicit) {
                literal = sym.name(); // the name keeps the capitals the grammar used
            }
            String decl = sym.name();
            String ref = sym.name();
            if (!implicit) {
                decl = unique(mangle(sym.name(), true), usedNames);
                ref = decl;
                if (referenced.contains(sym.id()) && decl.indexOf(' ') >= 0) {
                    ref = unique(mangle(sym.name(), false), usedNames);
                    warnings.add("Terminal '" + sym.name() + "' is used in rules, where a name cannot contain spaces; it is called '"
                            + ref + "' in the rules and the declaration");
                    decl = ref;
                }
                if (!decl.equals(sym.name())) {
                    warnings.add("Terminal '" + sym.name() + "' was renamed to '" + decl + "' (its name is not valid in a grammar)");
                }
            }
            terminals.put(e.getKey(), new Terminal(sym, e.getValue(), literal, decl, ref, implicit));
        }

        for (Symbol sym : virtual) {
            String bare = mangle(sym.name(), false);
            virtualRefs.put(sym.id(), bare.equals(sym.name()) ? bare : "'" + sym.name() + "'");
        }

        // terminal declarations (collects the character sets they use)
        List<String> terminalLines = new ArrayList<>();
        for (Terminal t : terminals.values()) {
            if (!t.implicit()) {
                terminalLines.add(terminalLine(t));
            }
        }

        StringBuilder out = new StringBuilder();
        if (comments) {
            out.append("! Rebuilt from ").append(sourceName == null ? "a compiled grammar table" : sourceName)
                    .append(" by goldie cgt2grm.\n");
            out.append("! The compiled table keeps the rules and the lexer's automaton, not the original text:\n");
            out.append("! patterns were derived from the automaton, and set names, comments and layout are new.\n\n");
        }
        parameter(out, "Name", lang.name());
        parameter(out, "Version", lang.version());
        parameter(out, "Author", lang.author());
        parameter(out, "About", lang.about());
        out.append("\"Case Sensitive\" = ").append(lang.caseSensitive() ? "True" : "False").append('\n');
        out.append("\"Start Symbol\" = ").append(lang.startSymbol().name()).append('\n');
        if (!virtual.isEmpty()) {
            out.append("\"Virtual Terminals\" =");
            virtual.forEach(s -> out.append(' ').append(virtualRefs.get(s.id())));
            out.append('\n');
        }
        out.append('\n');

        if (!definitions.isEmpty()) {
            if (comments) {
                out.append("! ---- Character sets\n\n");
            }
            for (Map.Entry<CharSet, CharSet> e : definitions.entrySet()) {
                out.append('{').append(setNames.get(e.getKey())).append("} = ").append(definition(e.getValue(), setNames.get(e.getKey()).length() + 4)).append('\n');
            }
            out.append('\n');
        }
        if (comments) {
            out.append("! ---- Terminals\n\n");
        }
        terminalLines.forEach(l -> out.append(l).append('\n'));
        out.append('\n');
        if (comments) {
            out.append("! ---- Rules\n\n");
        }
        rules(out);
        return out.toString();
    }

    private static final int WIDTH = 100;

    /** {@code Name = pattern}; a long alternation continues on lines that start with {@code |}, under the {@code =}. */
    private String terminalLine(Terminal t) {
        String owner = t.symbol().name();
        String head = t.declName() + " = ";
        List<String> parts = new ArrayList<>();
        if (t.regex() instanceof Alt alt) {
            alt.parts.forEach(p -> parts.add(render(p, 1, owner)));
        } else {
            return head + render(t.regex(), 0, owner);
        }
        String oneLine = head + String.join(" | ", parts);
        if (oneLine.length() <= WIDTH) {
            return oneLine;
        }
        StringBuilder sb = new StringBuilder(head).append(parts.get(0));
        String pad = " ".repeat(Math.max(0, t.declName().length() + 1));
        for (String part : parts.subList(1, parts.size())) {
            sb.append('\n').append(pad).append("| ").append(part);
        }
        return sb.toString();
    }

    private static boolean isLexical(Symbol s) {
        return switch (s.type()) {
            case TERMINAL, WHITESPACE, COMMENT_START, COMMENT_END, COMMENT_LINE -> true;
            default -> false;
        };
    }

    private boolean sameName(String name, String literal) {
        return lang.caseSensitive() ? name.equals(literal) : name.equalsIgnoreCase(literal);
    }

    private void parameter(StringBuilder out, String key, String value) {
        if (value == null || value.isEmpty()) {
            return;
        }
        String text = value.replaceAll("\\s+", " ").trim();
        out.append('"').append(key).append("\" = ").append(quoteParameter(text)).append('\n');
    }

    private static String quoteParameter(String text) {
        StringBuilder sb = new StringBuilder("'");
        for (char c : text.toCharArray()) {
            sb.append(c == '\'' ? "''" : String.valueOf(c));
        }
        return sb.append('\'').toString();
    }

    private void rules(StringBuilder out) {
        int previousHead = -1;
        List<Rule> rules = lang.rules();
        for (int i = 0; i < rules.size(); i++) {
            Rule r = rules.get(i);
            StringBuilder body = new StringBuilder();
            for (int s : r.subSymbolIndices()) {
                body.append(' ').append(reference(lang.symbol(s)));
            }
            if (r.symbolIndex() == previousHead) {
                out.append(" ".repeat(Math.max(0, lang.symbol(previousHead).name().length() + 1))).append("  |").append(body).append('\n');
            } else {
                if (previousHead >= 0) {
                    out.append('\n');
                }
                out.append(lang.symbol(r.symbolIndex()).name()).append(" ::=").append(body).append('\n');
            }
            previousHead = r.symbolIndex();
        }
    }

    private String reference(Symbol sym) {
        if (sym.type() == SymbolType.NON_TERMINAL) {
            return sym.name();
        }
        Terminal t = terminals.get(sym.id());
        if (t == null && virtualRefs.containsKey(sym.id())) {
            return virtualRefs.get(sym.id());
        }
        if (t == null) {
            return mangle(sym.name(), false);
        }
        return t.implicit() ? "'" + t.literal() + "'" : t.refName();
    }

    // ---- names -----------------------------------------------------------------------------------

    private static boolean validNameChar(char c, boolean allowSpace) {
        return c < 0x80 && (Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.' || (allowSpace && c == ' '));
    }

    private static String mangle(String name, boolean allowSpace) {
        StringBuilder sb = new StringBuilder();
        for (char c : name.toCharArray()) {
            sb.append(validNameChar(c, allowSpace) ? c : '_');
        }
        String result = sb.toString().strip();
        return result.isEmpty() ? "Terminal" : result;
    }

    private static String unique(String name, Set<String> used) {
        String candidate = name;
        for (int i = 2; !used.add(candidate.toLowerCase(Locale.ROOT)); i++) {
            candidate = name + "_" + i;
        }
        return candidate;
    }

    // ---- rendering regular expressions -----------------------------------------------------------

    private static boolean isSafeLiteralChar(int cp) {
        return cp >= 0x20 && cp <= 0x7E && cp != '\'';
    }

    private static boolean isSafeLiteral(String text) {
        return !text.isEmpty() && text.codePoints().allMatch(GrammarDecompiler::isSafeLiteralChar);
    }

    private static boolean isSafeSetChar(int cp) {
        return cp > 0x20 && cp <= 0x7E && cp != '\'' && cp != '[' && cp != ']';
    }

    /** The text if the expression is a plain string of single characters, else null. */
    private String literalText(Re re) {
        List<Re> parts = re instanceof Cat c ? c.parts : List.of(re);
        StringBuilder sb = new StringBuilder();
        for (Re p : parts) {
            if (!(p instanceof Chars c)) {
                return null;
            }
            int cp = singleChar(c.set);
            if (cp < 0) {
                return null;
            }
            sb.appendCodePoint(cp);
        }
        return sb.toString();
    }

    /** The character if the set is one character (or one letter in both cases, in a case-insensitive grammar). */
    private int singleChar(CharSet set) {
        if (set.size() == 1) {
            return set.toCodePoints()[0];
        }
        if (!lang.caseSensitive() && set.size() == 2) {
            int[] cps = set.toCodePoints();
            if (Character.toLowerCase(cps[0]) == Character.toLowerCase(cps[1])) {
                return Character.toLowerCase(cps[0]);
            }
        }
        return -1;
    }

    private String render(Re re, int precedence, String owner) {
        switch (re) {
            case Eps e -> {
                return "''"; // only reachable for a pattern that matches nothing but the empty text
            }
            case Chars c -> {
                return atom(c.set, owner);
            }
            case Alt a -> {
                List<String> parts = new ArrayList<>();
                a.parts.forEach(p -> parts.add(render(p, 1, owner)));
                String text = String.join(" | ", parts);
                return precedence >= 1 ? "(" + text + ")" : text;
            }
            case Cat c -> {
                List<String> parts = new ArrayList<>();
                StringBuilder literal = new StringBuilder();
                for (Re p : c.parts) {
                    int cp = p instanceof Chars ch ? singleChar(ch.set) : -1;
                    if (cp >= 0 && isSafeLiteralChar(cp)) {
                        literal.appendCodePoint(cp);
                        continue;
                    }
                    if (literal.length() > 0) {
                        parts.add("'" + literal + "'");
                        literal.setLength(0);
                    }
                    parts.add(render(p, 1, owner));
                }
                if (literal.length() > 0) {
                    parts.add("'" + literal + "'");
                }
                String text = String.join(" ", parts);
                return precedence >= 2 && parts.size() > 1 ? "(" + text + ")" : text;
            }
            case Rep r -> {
                return render(r.inner, 2, owner) + r.kind;
            }
            default -> throw new IllegalStateException();
        }
    }

    private String atom(CharSet set, String owner) {
        int cp = singleChar(set);
        if (cp >= 0) {
            if (isSafeLiteralChar(cp)) {
                return "'" + new String(Character.toChars(cp)) + "'";
            }
            return codeItem(cp);
        }
        String builtin = builtinName(set);
        if (builtin != null) {
            return "{" + builtin + "}";
        }
        CharSet folded = fold(set);
        if (folded.size() <= 6 && folded.toCodePoints().length > 0
                && java.util.Arrays.stream(folded.toCodePoints()).allMatch(GrammarDecompiler::isSafeSetChar)) {
            return "[" + new String(folded.toCodePoints(), 0, folded.toCodePoints().length) + "]";
        }
        return "{" + nameFor(set, owner) + "}";
    }

    private String codeItem(int cp) {
        String builtin = builtinName(CharSet.ofCodePoints(cp));
        return builtin != null ? "{" + builtin + "}" : "{&" + Integer.toHexString(cp).toUpperCase(Locale.ROOT) + "}";
    }

    /** In a case-insensitive grammar a set closed under case is written with its lower-case letters only. */
    private CharSet fold(CharSet set) {
        if (true) {
            return set;
        }
        List<Integer> kept = new ArrayList<>();
        for (int cp : set.toCodePoints()) {
            int lower = Character.toLowerCase(cp);
            int upper = Character.toUpperCase(cp);
            boolean closed = (lower == cp || set.matches(lower)) && (upper == cp || set.matches(upper));
            if (!closed) {
                return set;
            }
            if (lower == cp || !set.matches(lower)) {
                kept.add(cp);
            }
        }
        return CharSet.ofCodePoints(kept.stream().mapToInt(Integer::intValue).toArray());
    }

    private static final List<String> NAMEABLE = List.of("HT", "LF", "VT", "FF", "CR", "Space", "NBSP", "Digit",
            "Letter", "AlphaNumeric", "Printable", "Whitespace", "All Whitespace", "All Valid", "Control Codes",
            "Printable Extended", "ANSI Mapped", "ANSI Printable", "Letter Extended");

    private String builtinName(CharSet set) {
        for (String name : NAMEABLE) {
            CharSet candidate = builtins.get(name);
            if (candidate != null && candidate.equals(set)) {
                return name.equals("AlphaNumeric") ? "Alphanumeric" : name;
            }
        }
        return null;
    }

    private String nameFor(CharSet set, String owner) {
        String existing = setNames.get(set);
        if (existing != null) {
            return existing;
        }
        String base = describe(set);
        if (base == null) {
            base = owner.replaceAll("[{}]", "").strip() + " Chars";
        }
        // a well-known set that the definition builds on has to be defined before it
        Decomp d = decompose(set, true);
        if (d.known() != null) {
            registerKnown(d.known());
        }
        return register(set, base);
    }

    private String register(CharSet set, String base) {
        String name = base;
        for (int i = 2; !usedSetNames.add(name.toLowerCase(Locale.ROOT)) || builtins.contains(name); i++) {
            name = base + " " + i;
        }
        setNames.put(set, name);
        definitions.put(set, set);
        return name;
    }

    private void registerKnown(Known k) {
        CharSet set = norm(k.set());
        if (!setNames.containsKey(set)) {
            knownRegistered.add(set);
            register(set, k.name());
        }
    }

    private final Set<CharSet> knownRegistered = new HashSet<>();

    // ---- naming sets after what they contain -----------------------------------------------------

    private static CharSet span(int... bounds) {
        CharSet set = CharSet.ofCodePoints();
        for (int i = 0; i < bounds.length; i += 2) {
            for (int cp = bounds[i]; cp <= bounds[i + 1]; cp++) {
                set = set.union(CharSet.ofCodePoints(cp));
            }
        }
        return set;
    }

    private record Known(String name, CharSet set) {}

    private List<Known> known() {
        return List.of(
                new Known("Hex Digit", span('0', '9', 'A', 'F', 'a', 'f')),
                new Known("Octal Digit", span('0', '7')),
                new Known("Binary Digit", span('0', '1')),
                new Known("Nonzero Digit", span('1', '9')),
                new Known("Lowercase Letter", span('a', 'z')),
                new Known("Uppercase Letter", span('A', 'Z')),
                new Known("Sign", span('+', '+', '-', '-')),
                new Known("Newline Char", span('\n', '\n', '\r', '\r')));
    }

    private static final Map<Character, String> CHAR_NAMES = Map.ofEntries(
            Map.entry('_', "Underscore"), Map.entry('-', "Hyphen"), Map.entry('.', "Dot"), Map.entry(',', "Comma"),
            Map.entry(';', "Semicolon"), Map.entry(':', "Colon"), Map.entry('!', "Bang"), Map.entry('?', "Question Mark"),
            Map.entry('\'', "Apostrophe"), Map.entry('"', "Quote"), Map.entry('(', "Left Paren"),
            Map.entry(')', "Right Paren"), Map.entry('[', "Left Bracket"), Map.entry(']', "Right Bracket"),
            Map.entry('{', "Left Brace"), Map.entry('}', "Right Brace"), Map.entry('@', "At"), Map.entry('*', "Star"),
            Map.entry('/', "Slash"), Map.entry('\\', "Backslash"), Map.entry('&', "Ampersand"), Map.entry('#', "Hash"),
            Map.entry('%', "Percent"), Map.entry('`', "Backtick"), Map.entry('^', "Caret"), Map.entry('+', "Plus"),
            Map.entry('<', "Less"), Map.entry('=', "Equals"), Map.entry('>', "Greater"), Map.entry('|', "Pipe"),
            Map.entry('~', "Tilde"), Map.entry('$', "Dollar"), Map.entry(' ', "Space"));

    private String charName(int cp) {
        if (cp < 0x80 && CHAR_NAMES.containsKey((char) cp)) {
            return CHAR_NAMES.get((char) cp);
        }
        if (cp < 0x80 && Character.isLetterOrDigit(cp)) {
            return String.valueOf(Character.toUpperCase((char) cp));
        }
        String builtin = builtinName(CharSet.ofCodePoints(cp));
        return builtin;
    }

    /** A name for the set that says what is in it, or null if nothing short and clear can be said. */
    private String describe(CharSet set) {
        for (Known k : known()) {
            if (norm(k.set()).equals(set)) {
                return k.name();
            }
        }
        Decomp d = decompose(set, true);
        int[] extra = d.extra().toCodePoints();
        if (extra.length == 0 || extra.length > 3) {
            return null;
        }
        List<String> names = new ArrayList<>();
        for (int cp : extra) {
            String n = charName(cp);
            if (n == null) {
                return null;
            }
            names.add(n);
        }
        if (d.base() == null) {
            return String.join(" Or ", names);
        }
        String name = d.base() + (d.sign() == '+' ? " Plus " : " Minus ") + String.join(" ", names);
        return name.length() <= 36 ? name : null;
    }

    // ---- set definitions -------------------------------------------------------------------------

    private static final List<String> BASES = List.of("Letter", "Digit", "AlphaNumeric", "Printable", "Whitespace",
            "All Whitespace", "All Valid", "Printable Extended", "Control Codes");

    /** A set as a builtin set with some characters added or taken away ({@code base} is null: listed in full). */
    private record Decomp(String base, char sign, CharSet extra, List<String> pieces, Known known) {}

    /** Which sets could serve as the base: the builtin ones and, if allowed, the well-known ones (Hex Digit...). */
    private Decomp decompose(CharSet full, boolean withKnown) {
        Decomp best = new Decomp(null, '+', full, items(full), null);
        int bestCost = itemCount(full) + 2; // a base wins a tie: {Digit} + [_] reads better than {&30 .. &39} + [_]
        List<Known> candidates = new ArrayList<>();
        for (String base : BASES) {
            CharSet b = builtins.get(base);
            if (b != null) {
                candidates.add(new Known(base.equals("AlphaNumeric") ? "Alphanumeric" : base, b));
            }
        }
        boolean builtinOnly = !withKnown;
        if (withKnown) {
            for (Known k : known()) {
                candidates.add(new Known(k.name(), norm(k.set())));
            }
        }
        for (Known c : candidates) {
            if (c.set().equals(full)) {
                continue;
            }
            boolean isKnown = known().stream().anyMatch(k -> k.name().equals(c.name()));
            Known marker = isKnown ? c : null;
            if (contains(full, c.set())) {
                CharSet extra = full.minus(c.set());
                if (1 + itemCount(extra) < bestCost) {
                    bestCost = 1 + itemCount(extra);
                    best = new Decomp(c.name(), '+', extra, items(extra), marker);
                }
            } else if (contains(c.set(), full)) {
                CharSet removed = c.set().minus(full);
                if (1 + itemCount(removed) < bestCost) {
                    bestCost = 1 + itemCount(removed);
                    best = new Decomp(c.name(), '-', removed, items(removed), marker);
                }
            }
        }
        return builtinOnly && best.known() != null ? best : best;
    }

    /** The definition's text; it continues on lines that start with {@code +} or {@code -} when it is long. */
    private String definition(CharSet set, int indentOfFirstLine) {
        Decomp d = decompose(set, !knownRegistered.contains(set));
        List<String> parts = new ArrayList<>();
        if (d.base() != null) {
            parts.add("{" + d.base() + "}");
            d.pieces().forEach(p -> parts.add(d.sign() + " " + p));
        } else if (d.pieces().isEmpty()) {
            parts.add("[]");
        } else {
            parts.add(d.pieces().get(0));
            d.pieces().subList(1, d.pieces().size()).forEach(p -> parts.add("+ " + p));
        }
        String oneLine = String.join(" ", parts);
        if (indentOfFirstLine + oneLine.length() <= WIDTH) {
            return oneLine;
        }
        StringBuilder sb = new StringBuilder(parts.get(0));
        for (String part : parts.subList(1, parts.size())) {
            sb.append("\n    ").append(part);
        }
        return sb.toString();
    }

    private static boolean contains(CharSet outer, CharSet inner) {
        return inner.minus(outer).isEmpty();
    }

    /** A short run of ordinary characters, which reads better as {@code [ABCDEF]} than as a range of codes. */
    private static boolean isSafeRun(CharSet.Range r) {
        if (r.end() - r.start() >= 6) {
            return false;
        }
        for (int cp = r.start(); cp <= r.end(); cp++) {
            if (!isSafeSetChar(cp)) {
                return false;
            }
        }
        return true;
    }

    private int itemCount(CharSet set) {
        int safe = 0;
        int others = 0;
        for (CharSet.Range r : set.ranges()) {
            if (isSafeRun(r)) {
                safe++;
            } else {
                others++;
            }
        }
        return others + (safe > 0 ? 1 : 0);
    }

    /** The set as separate items: one {@code [chars]} literal, then named or numbered characters and ranges. */
    private List<String> items(CharSet set) {
        StringBuilder literal = new StringBuilder();
        List<String> pieces = new ArrayList<>();
        for (CharSet.Range r : set.ranges()) {
            if (isSafeRun(r)) {
                for (int cp = r.start(); cp <= r.end(); cp++) {
                    literal.appendCodePoint(cp);
                }
            } else if (r.start() == r.end()) {
                pieces.add(codeItem(r.start()));
            } else {
                pieces.add("{&" + Integer.toHexString(r.start()).toUpperCase(Locale.ROOT) + " .. &"
                        + Integer.toHexString(r.end()).toUpperCase(Locale.ROOT) + "}");
            }
        }
        if (literal.length() > 0) {
            pieces.add(0, "[" + literal + "]");
        }
        return pieces;
    }
}
