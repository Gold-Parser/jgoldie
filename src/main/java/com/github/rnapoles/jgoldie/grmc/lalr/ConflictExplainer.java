package com.github.rnapoles.jgoldie.grmc.lalr;

import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;

/**
 * Explains an LALR conflict with an example instead of only the state number: an input that gets the parser into the
 * conflict, and the two ways of reading it that compete, written as bracketed derivations.
 *
 * <p>For a shift/reduce conflict of "if a if b c" followed by {@code else}, the explanation reads
 * <pre>
 *   Example input that triggers it:
 *     if Id if Id Id • else
 *   Shift (taken):
 *     if Id [&lt;Stmt&gt; if Id &lt;Stmt&gt; • else &lt;Stmt&gt;]
 *   Reduce (not taken):
 *     [&lt;Stmt&gt; if Id [&lt;Stmt&gt; if Id &lt;Stmt&gt;] • else &lt;Stmt&gt;]
 * </pre>
 * The {@code •} is where the parser is, between what it has read and the next token. A reading is a parse in which each
 * bracket is one rule applied to what is inside; the part after the bullet is filled in with shortest derivations.
 *
 * <p>An LALR state is reached by many inputs, and the lookahead of a reduction only holds in some of them, so the
 * input is searched for: the cheapest path into the state, in terminals, after which the reduction really can be
 * followed by the lookahead. If there is none within the search limit (it happens when LALR merges states), the
 * cheapest path is shown with a note.
 */
public final class ConflictExplainer {
    private static final int SEARCH_LIMIT = 200_000;
    private static final int MAX_DEPTH = 80;
    private static final int MAX_REDUCTIONS = 200;
    private static final String BULLET = "•";

    private final LalrAnalysis analysis;
    private final ShortestInputs shortest;

    public ConflictExplainer(LalrAnalysis analysis) {
        this.analysis = analysis;
        this.shortest = new ShortestInputs(analysis);
    }

    // ---- the entry points ------------------------------------------------------------------------

    /** The explanation for a shift/reduce conflict, as indented lines ending with a newline; empty if unreachable. */
    public String shiftReduce(int state, int terminal, List<Integer> reduceRules) {
        Located located = locate(state, terminal, reduceRules);
        if (located == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        header(out, located, terminal);
        List<String> shifts = shiftReadings(located.path(), state, terminal);
        out.append("  Shift").append(shifts.size() > 1 ? " (any of these; the parser shifts)" : " (the parser does this)")
                .append(":\n");
        shifts.forEach(s -> out.append("    ").append(s).append('\n'));
        readings(out, located, state, terminal, reduceRules, "Reduce (ignored)");
        return out.toString();
    }

    /** The explanation for a reduce/reduce conflict on {@code terminal}; empty if the state cannot be reached. */
    public String reduceReduce(int state, int terminal) {
        List<Integer> rules = reductions(state, terminal);
        if (rules.size() < 2) {
            return "";
        }
        Located located = locate(state, terminal, rules);
        if (located == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        header(out, located, terminal);
        readings(out, located, state, terminal, rules, "Reduce");
        return out.toString();
    }

    /**
     * A short, structured account of a conflict for editors and {@code lint}: the shortest input that gets the parser
     * there and the competing items, each with a hint in words.
     *
     * @param after   the shortest input (terminals) after which the conflict arises; null if no finite input reaches the state
     * @param shifts  the items that shift the lookahead, such as {@code <E> ::= <E> '+' . <E>}; empty for reduce/reduce
     * @param reduces the items that reduce, such as {@code <E> ::= <E> '+' <E> .}
     * @param exact   false when LALR merged states so that {@code after} only approximately leads to the conflict
     */
    public record Brief(String after, List<String> shifts, List<String> reduces, boolean exact) {}

    /** The brief account of the conflict on {@code terminal} in {@code state}; shifts are empty for reduce/reduce. */
    public Brief brief(int state, int terminal, List<Integer> reduceRules, boolean shiftReduce) {
        Located located = locate(state, terminal, reduceRules);
        String after = located == null ? null : located.prefix();
        List<String> shifts = new ArrayList<>();
        if (shiftReduce) {
            for (LalrAnalysis.Item item : analysis.states().get(state).items()) {
                if (symbolAfterMarker(item) == terminal && shifts.size() < 3) {
                    shifts.add(itemText(item.ruleId(), item.marker())
                            + "      (keep reading " + name(terminal) + ")");
                }
            }
        }
        List<String> reduces = new ArrayList<>();
        for (int rule : reduceRules) {
            String head = analysis.symbols().get(analysis.rules().get(rule).symbolIndex()).name();
            reduces.add(itemText(rule, analysis.rules().get(rule).subSymbolIndices().size())
                    + (shiftReduce ? "      (finish " + head + " first)" : "      (read it as " + head + ")"));
        }
        return new Brief(after, shifts, reduces, located != null && located.complete());
    }

    /** A rule with the position marked by a dot, such as {@code <E> ::= <E> '+' . <E>}. */
    private String itemText(int rule, int marker) {
        Rule r = analysis.rules().get(rule);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < r.subSymbolIndices().size(); i++) {
            if (i == marker) {
                parts.add(".");
            }
            parts.add(name(r.subSymbolIndices().get(i)));
        }
        if (marker >= r.subSymbolIndices().size()) {
            parts.add(".");
        }
        return analysis.symbols().get(r.symbolIndex()).name() + " ::= " + join(parts);
    }

    /** The example alone: the shortest input reaching the state, then {@code •} and the lookahead. */
    public Optional<String> example(int state, int terminal) {
        return shortest.reaching(state).map(terminals -> join(terminals.stream().map(this::name).toList())
                + (terminals.isEmpty() ? "" : " ") + BULLET + " " + display(terminal));
    }

    // ---- readings --------------------------------------------------------------------------------

    private void header(StringBuilder out, Located located, int terminal) {
        out.append("  Example input that triggers it:\n    ").append(located.prefix()).append(' ').append(BULLET)
                .append(' ').append(display(terminal)).append('\n');
        if (!located.complete()) {
            out.append("    (no single input lets every reduction below be followed by this token: LALR merged\n"
                    + "     parser states reached in different contexts, so each reduction is shown with its own input)\n");
        }
    }

    private void readings(StringBuilder out, Located located, int state, int terminal, List<Integer> rules, String label) {
        boolean several = rules.size() > 1;
        for (int rule : rules) {
            String title = several || label.equals("Reduce") ? label + " by " + ruleName(rule) : label;
            Located own = located;
            if (!located.complete()) {
                own = locate(state, terminal, List.of(rule));
            }
            Optional<String> reading = own == null || !own.complete() ? Optional.empty()
                    : reduceReading(own.path(), rule, terminal);
            if (reading.isPresent() && own != located) {
                out.append("  ").append(title).append(", for the input ").append(own.prefix()).append(' ').append(BULLET)
                        .append(' ').append(display(terminal)).append(":\n");
            } else {
                out.append("  ").append(title).append(":\n");
            }
            out.append("    ").append(reading.orElse("(this reduction cannot be followed by " + display(terminal)
                    + " in the example above)")).append('\n');
        }
    }

    private String ruleName(int rule) {
        Rule r = analysis.rules().get(rule);
        StringBuilder sb = new StringBuilder(analysis.symbols().get(r.symbolIndex()).name()).append(" ::=");
        r.subSymbolIndices().forEach(s -> sb.append(' ').append(name(s)));
        return sb.toString();
    }

    /** One entry of the simulated parse stack: the symbol, the state after it and what it stands for, as text. */
    private record Entry(int symbol, int state, String text) {}

    private List<Entry> stackOf(List<int[]> path) {
        List<Entry> stack = new ArrayList<>();
        stack.add(new Entry(-1, 0, ""));
        for (int[] step : path) {
            stack.add(new Entry(step[0], step[1], textOf(step[0])));
        }
        return stack;
    }

    private String textOf(int symbol) {
        List<Integer> derivation = shortest.derivation(symbol);
        return derivation == null ? name(symbol) : join(derivation.stream().map(this::name).toList());
    }

    private List<String> shiftReadings(List<int[]> path, int state, int terminal) {
        List<String> readings = new ArrayList<>();
        for (LalrAnalysis.Item item : analysis.states().get(state).items()) {
            if (symbolAfterMarker(item) == terminal && readings.size() < 3) {
                readings.add(shiftFrom(stackOf(path), item, terminal));
            }
        }
        return readings;
    }

    /** Takes the first {@code marker} entries off the stack into a bracket around the item, with the rest filled in. */
    private String shiftFrom(List<Entry> stack, LalrAnalysis.Item item, int terminal) {
        Rule rule = analysis.rules().get(item.ruleId());
        int marker = item.marker();
        List<String> inside = new ArrayList<>();
        // LALR may merge states, so the path found can be shorter than the item's marker (the stack's first entry is
        // a sentinel): the symbols that the path does not supply are filled in from the rule itself.
        int taken = Math.max(0, Math.min(marker, stack.size() - 1));
        for (int i = 0; i < marker - taken; i++) {
            inside.add(textOf(rule.subSymbolIndices().get(i)));
        }
        for (int i = stack.size() - taken; i < stack.size(); i++) {
            inside.add(stack.get(i).text());
        }
        inside.add(BULLET);
        inside.add(name(terminal));
        for (int i = marker + 1; i < rule.subSymbolIndices().size(); i++) {
            inside.add(textOf(rule.subSymbolIndices().get(i)));
        }
        List<String> parts = new ArrayList<>();
        for (int i = 1; i < stack.size() - taken; i++) {
            parts.add(stack.get(i).text());
        }
        parts.add("[" + analysis.symbols().get(rule.symbolIndex()).name() + " " + join(inside) + "]");
        return join(parts);
    }

    /** The reading in which {@code rule} is reduced first; empty if that cannot be followed by {@code terminal}. */
    private Optional<String> reduceReading(List<int[]> path, int rule, int terminal) {
        List<Entry> stack = stackOf(path);
        int next = rule;
        for (int steps = 0; steps < MAX_REDUCTIONS; steps++) {
            Rule r = analysis.rules().get(next);
            int size = r.subSymbolIndices().size();
            if (size >= stack.size()) {
                return Optional.empty();
            }
            List<String> popped = new ArrayList<>();
            for (int i = 0; i < size; i++) {
                popped.add(0, stack.remove(stack.size() - 1).text());
            }
            Integer target = analysis.states().get(stack.get(stack.size() - 1).state()).transitions().get(r.symbolIndex());
            if (target == null) {
                return Optional.empty();
            }
            String head = analysis.symbols().get(r.symbolIndex()).name();
            stack.add(new Entry(r.symbolIndex(), target, "[" + head + (popped.isEmpty() ? "" : " " + join(popped)) + "]"));

            LalrAnalysis.StateInfo top = analysis.states().get(target);
            if (top.transitions().containsKey(terminal) && analysis.symbols().get(terminal).type() != SymbolType.NON_TERMINAL) {
                for (LalrAnalysis.Item item : top.items()) {
                    if (symbolAfterMarker(item) == terminal && item.marker() < stack.size()) {
                        return Optional.of(shiftFrom(stack, item, terminal));
                    }
                }
                return Optional.empty();
            }
            Integer further = reductionOn(top, terminal);
            if (further == null) {
                if (acceptsOn(top, terminal)) {
                    List<String> all = new ArrayList<>();
                    for (int i = 1; i < stack.size(); i++) {
                        all.add(stack.get(i).text());
                    }
                    all.add(BULLET);
                    return Optional.of(join(all));
                }
                return Optional.empty();
            }
            next = further;
        }
        return Optional.empty();
    }

    private Integer reductionOn(LalrAnalysis.StateInfo state, int terminal) {
        for (LalrAnalysis.Item item : state.items()) {
            Rule rule = analysis.rules().get(item.ruleId());
            if (item.ruleId() != analysis.startRuleId() && item.marker() == rule.subSymbolIndices().size()
                    && item.lookaheads().contains(terminal)) {
                return item.ruleId();
            }
        }
        return null;
    }

    private boolean acceptsOn(LalrAnalysis.StateInfo state, int terminal) {
        return analysis.symbols().get(terminal).type() == SymbolType.EOF
                && state.items().stream().anyMatch(i -> i.ruleId() == analysis.startRuleId() && i.marker() == 1);
    }

    /** The rules that can be reduced in the state when {@code terminal} comes next. */
    private List<Integer> reductions(int state, int terminal) {
        List<Integer> rules = new ArrayList<>();
        for (LalrAnalysis.Item item : analysis.states().get(state).items()) {
            Rule rule = analysis.rules().get(item.ruleId());
            if (item.ruleId() != analysis.startRuleId() && item.marker() == rule.subSymbolIndices().size()
                    && item.lookaheads().contains(terminal) && !rules.contains(item.ruleId())) {
                rules.add(item.ruleId());
            }
        }
        return rules;
    }

    // ---- finding an input ------------------------------------------------------------------------

    /** The path into the state: (symbol, state) steps from the start state; {@code complete} if every reduction can follow. */
    private record Located(List<int[]> path, String prefix, boolean complete) {}

    private record Node(int cost, int symbol, int state, Node parent, int depth) {}

    private Located locate(int state, int terminal, List<Integer> rules) {
        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingInt(Node::cost)
                .thenComparingInt(Node::depth));
        queue.add(new Node(0, -1, 0, null, 0));
        Node cheapest = null;
        int visited = 0;
        while (!queue.isEmpty() && visited++ < SEARCH_LIMIT) {
            Node node = queue.poll();
            if (node.state() == state) {
                List<int[]> path = pathOf(node);
                if (cheapest == null) {
                    cheapest = node;
                }
                if (rules.stream().allMatch(r -> reduceReading(path, r, terminal).isPresent())) {
                    return new Located(path, prefixOf(path), true);
                }
            }
            if (node.depth() >= MAX_DEPTH) {
                continue;
            }
            for (Map.Entry<Integer, Integer> t : analysis.states().get(node.state()).transitions().entrySet()) {
                List<Integer> derivation = shortest.derivation(t.getKey());
                if (derivation != null) {
                    queue.add(new Node(node.cost() + derivation.size(), t.getKey(), t.getValue(), node, node.depth() + 1));
                }
            }
        }
        if (cheapest == null) {
            Optional<List<Integer>> fallback = shortest.reaching(state);
            if (fallback.isEmpty()) {
                return null;
            }
            return new Located(List.of(), join(fallback.get().stream().map(this::name).toList()), false);
        }
        List<int[]> path = pathOf(cheapest);
        return new Located(path, prefixOf(path), false);
    }

    private static List<int[]> pathOf(Node node) {
        List<int[]> path = new ArrayList<>();
        for (Node n = node; n.parent() != null; n = n.parent()) {
            path.add(0, new int[] {n.symbol(), n.state()});
        }
        return path;
    }

    private String prefixOf(List<int[]> path) {
        return join(path.stream().map(step -> textOf(step[0])).toList());
    }

    // ---- small helpers ---------------------------------------------------------------------------

    private int symbolAfterMarker(LalrAnalysis.Item item) {
        List<Integer> body = analysis.rules().get(item.ruleId()).subSymbolIndices();
        return item.marker() < body.size() ? body.get(item.marker()) : -1;
    }

    private String name(int symbol) {
        return analysis.symbols().get(symbol).name();
    }

    private String display(int terminal) {
        return analysis.symbols().get(terminal).type() == SymbolType.EOF ? "(end of input)" : name(terminal);
    }

    private static String join(List<String> parts) {
        return String.join(" ", parts.stream().filter(p -> !p.isEmpty()).toList());
    }
}
