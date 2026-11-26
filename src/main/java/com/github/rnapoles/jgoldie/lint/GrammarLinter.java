package com.github.rnapoles.jgoldie.lint;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic.Kind;
import com.github.rnapoles.jgoldie.diagnostic.Diagnostic.Severity;
import com.github.rnapoles.jgoldie.grmc.lalr.LalrAnalysis;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.LalrState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Looks for things in a compiled grammar that are usually mistakes: terminals no rule uses, non-terminals that
 * cannot be reached or derive nothing, left recursion, and rules the parser table never reduces. It works on
 * the tables, so it applies to a {@code .cgt} as well as to a compiled {@code .grm}.
 */
public final class GrammarLinter {

    /** What can be checked; the {@code code} is the name used by {@code --skip}. */
    public enum Check {
        UNUSED_TERMINAL("unused-terminal", Kind.UNUSED_TERMINAL),
        UNREACHABLE("unreachable", Kind.UNREACHABLE_NONTERMINAL),
        NON_PRODUCTIVE("non-productive", Kind.NON_PRODUCTIVE_NONTERMINAL),
        LEFT_RECURSION("left-recursion", Kind.LEFT_RECURSION),
        NEVER_REDUCED("never-reduced", Kind.UNREDUCED_RULE),
        CONFLICT("conflict", Kind.CONFLICT);

        private final String code;
        private final Kind kind;

        Check(String code, Kind kind) {
            this.code = code;
            this.kind = kind;
        }

        public String code() {
            return code;
        }

        public Kind kind() {
            return kind;
        }

        public static Check fromCode(String code) {
            for (Check c : values()) {
                if (c.code.equalsIgnoreCase(code.strip())) {
                    return c;
                }
            }
            throw new IllegalArgumentException("Unknown check '" + code + "'");
        }
    }

    /**
     * @param symbol the name of the symbol the finding is about (where a source location is looked up), or null
     * @param rule   the index of the rule it is about, or -1
     */
    public record Finding(Check check, Severity severity, String message, String symbol, int rule) {}

    private final Language lang;
    private final List<Rule> rules;
    private final Set<Integer> nullable = new HashSet<>();
    private final Set<Integer> reachable = new HashSet<>();
    private final Set<Integer> productive = new HashSet<>();

    private GrammarLinter(Language lang) {
        this.lang = lang;
        this.rules = lang.rules();
    }

    public static List<Finding> lint(Language language, Set<Check> checks) {
        return new GrammarLinter(language).run(checks);
    }

    /**
     * Like {@link #lint(Language, Set)}, and, if {@code analysis} (what the LALR generator kept) is given and the
     * {@link Check#CONFLICT} check is on, one finding per LALR conflict that shows the shortest input causing it.
     */
    public static List<Finding> lint(Language language, Set<Check> checks, LalrAnalysis analysis) {
        List<Finding> findings = lint(language, checks);
        if (analysis != null && checks.contains(Check.CONFLICT)) {
            findings.addAll(ConflictFindings.of(language, analysis));
        }
        return findings;
    }

    public static List<Finding> lint(Language language) {
        return lint(language, EnumSet.allOf(Check.class));
    }

    private boolean isNonTerminal(int symbol) {
        return lang.symbol(symbol).type() == SymbolType.NON_TERMINAL;
    }

    private String ruleText(int index) {
        Rule r = rules.get(index);
        StringBuilder sb = new StringBuilder(lang.symbol(r.symbolIndex()).name()).append(" ::=");
        for (int s : r.subSymbolIndices()) {
            sb.append(' ').append(lang.symbol(s).name());
        }
        return sb.toString();
    }

    private List<Finding> run(Set<Check> checks) {
        computeNullable();
        computeProductive();
        computeReachable();

        List<Finding> findings = new ArrayList<>();
        if (checks.contains(Check.UNUSED_TERMINAL)) {
            unusedTerminals(findings);
        }
        if (checks.contains(Check.UNREACHABLE)) {
            unreachable(findings);
        }
        if (checks.contains(Check.NON_PRODUCTIVE)) {
            nonProductive(findings);
        }
        if (checks.contains(Check.LEFT_RECURSION)) {
            leftRecursion(findings);
        }
        if (checks.contains(Check.NEVER_REDUCED)) {
            neverReduced(findings);
        }
        return findings;
    }

    // ---- fixpoints -------------------------------------------------------------------------------

    private void computeNullable() {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Rule r : rules) {
                if (!nullable.contains(r.symbolIndex()) && nullable.containsAll(r.subSymbolIndices())) {
                    nullable.add(r.symbolIndex());
                    changed = true;
                }
            }
        }
    }

    private void computeProductive() {
        for (Symbol s : lang.symbols()) {
            if (s.type() != SymbolType.NON_TERMINAL) {
                productive.add(s.id());
            }
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Rule r : rules) {
                if (!productive.contains(r.symbolIndex()) && productive.containsAll(r.subSymbolIndices())) {
                    productive.add(r.symbolIndex());
                    changed = true;
                }
            }
        }
    }

    private void computeReachable() {
        Map<Integer, List<Rule>> byHead = new HashMap<>();
        for (Rule r : rules) {
            byHead.computeIfAbsent(r.symbolIndex(), k -> new ArrayList<>()).add(r);
        }
        Deque<Integer> todo = new ArrayDeque<>();
        reachable.add(lang.startSymbolIndex());
        todo.add(lang.startSymbolIndex());
        while (!todo.isEmpty()) {
            for (Rule r : byHead.getOrDefault(todo.pop(), List.of())) {
                for (int s : r.subSymbolIndices()) {
                    if (reachable.add(s)) {
                        todo.add(s);
                    }
                }
            }
        }
    }

    // ---- checks ----------------------------------------------------------------------------------

    private void unusedTerminals(List<Finding> out) {
        Set<Integer> used = new HashSet<>();
        rules.forEach(r -> used.addAll(r.subSymbolIndices()));
        for (Symbol s : lang.symbols()) {
            if (s.type() == SymbolType.TERMINAL && !used.contains(s.id())) {
                out.add(new Finding(Check.UNUSED_TERMINAL, Severity.WARNING,
                        "Terminal '%s' is never used in a rule".formatted(s.name()), s.name(), -1));
            }
        }
    }

    private void unreachable(List<Finding> out) {
        for (Symbol s : lang.symbols()) {
            if (s.type() == SymbolType.NON_TERMINAL && !reachable.contains(s.id())) {
                out.add(new Finding(Check.UNREACHABLE, Severity.WARNING,
                        "%s cannot be reached from the start symbol %s".formatted(s.name(), lang.startSymbol().name()),
                        s.name(), -1));
            }
        }
    }

    private void nonProductive(List<Finding> out) {
        for (Symbol s : lang.symbols()) {
            if (s.type() == SymbolType.NON_TERMINAL && !productive.contains(s.id())) {
                boolean start = s.id() == lang.startSymbolIndex();
                out.add(new Finding(Check.NON_PRODUCTIVE, start ? Severity.ERROR : Severity.WARNING,
                        (start ? "The start symbol %s derives no sentence: every rule for it needs a non-terminal that "
                                + "never ends (recursion without a base case?)"
                                : "%s derives no sentence of terminals, so its rules can never be used "
                                        + "(recursion without a base case?)").formatted(s.name()),
                        s.name(), -1));
            }
        }
    }

    /** First-symbol graph: A -> B when a rule A ::= (empty-able prefix) B ... exists. */
    private void leftRecursion(List<Finding> out) {
        record Edge(int to, int rule, boolean hidden) {}
        Map<Integer, List<Edge>> graph = new HashMap<>();
        for (int i = 0; i < rules.size(); i++) {
            Rule r = rules.get(i);
            if (!reachable.contains(r.symbolIndex()) || !productive.contains(r.symbolIndex())) {
                continue;
            }
            boolean hidden = false;
            for (int s : r.subSymbolIndices()) {
                if (isNonTerminal(s)) {
                    graph.computeIfAbsent(r.symbolIndex(), k -> new ArrayList<>()).add(new Edge(s, i, hidden));
                }
                if (!nullable.contains(s)) {
                    break;
                }
                hidden = true;
            }
        }
        Set<Integer> done = new HashSet<>();
        for (Symbol start : lang.symbols()) {
            int a = start.id();
            if (start.type() != SymbolType.NON_TERMINAL || done.contains(a) || !graph.containsKey(a)) {
                continue;
            }
            // shortest way back to a
            Map<Integer, Edge> via = new HashMap<>();
            Map<Integer, Integer> from = new HashMap<>();
            Deque<Integer> queue = new ArrayDeque<>(List.of(a));
            Set<Integer> seen = new HashSet<>();
            boolean found = false;
            while (!queue.isEmpty() && !found) {
                int cur = queue.poll();
                for (Edge e : graph.getOrDefault(cur, List.of())) {
                    if (e.to() == a) {
                        via.put(a, e);
                        from.put(a, cur);
                        found = true;
                        break;
                    }
                    if (seen.add(e.to())) {
                        via.put(e.to(), e);
                        from.put(e.to(), cur);
                        queue.add(e.to());
                    }
                }
            }
            if (!found) {
                continue;
            }
            List<Integer> cycle = new ArrayList<>();
            List<Edge> edges = new ArrayList<>();
            int cur = a;
            do {
                cycle.add(0, cur);
                edges.add(0, via.get(cur));
                cur = from.get(cur);
            } while (cur != a);
            cycle.add(0, a);
            done.addAll(cycle);
            boolean direct = cycle.size() == 2;
            boolean hidden = edges.stream().anyMatch(Edge::hidden);
            StringBuilder path = new StringBuilder();
            for (int i = 0; i < cycle.size(); i++) {
                path.append(i == 0 ? "" : " -> ").append(lang.symbol(cycle.get(i)).name());
            }
            String message = direct
                    ? "%s is directly left-recursive (rule #%d: %s)".formatted(start.name(), edges.get(0).rule(),
                            ruleText(edges.get(0).rule()))
                    : "Indirect left recursion: " + path;
            if (hidden) {
                message += " (a nullable prefix hides it: the recursion starts after something that can be empty)";
            }
            if (direct && !hidden) {
                message += ". This is normal for an LALR parser (use --skip left-recursion to ignore it)";
            }
            out.add(new Finding(Check.LEFT_RECURSION, Severity.WARNING, message, start.name(), edges.get(0).rule()));
        }
    }

    private void neverReduced(List<Finding> out) {
        Set<Integer> reduced = new TreeSet<>();
        for (LalrState state : lang.lalrStates()) {
            Set<Integer> decided = new HashSet<>();
            for (LalrAction a : state.actions()) {
                // when a conflict left several actions for one symbol, the parser takes the first
                if (decided.add(a.symbolId()) && a.type() == LalrActionType.REDUCE) {
                    reduced.add(a.target());
                }
            }
        }
        for (int i = 0; i < rules.size(); i++) {
            Rule r = rules.get(i);
            // rules of unreachable or non-productive non-terminals are reported for those already
            if (!reduced.contains(i) && reachable.contains(r.symbolIndex()) && productive.contains(r.symbolIndex())
                    && productive.containsAll(r.subSymbolIndices())) {
                out.add(new Finding(Check.NEVER_REDUCED, Severity.WARNING,
                        "Rule #%d (%s) is never reduced: the parser table has no reduce action for it, which usually "
                                .formatted(i, ruleText(i))
                                + "means a conflict is always resolved in favour of another rule or action",
                        lang.symbol(r.symbolIndex()).name(), i));
            }
        }
    }
}
