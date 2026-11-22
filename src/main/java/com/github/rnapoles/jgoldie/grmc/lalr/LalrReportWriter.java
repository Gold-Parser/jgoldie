package com.github.rnapoles.jgoldie.grmc.lalr;

import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.SymbolDescriptions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Writes the report of {@code grmc --report}: every conflict explained, then the rules, then every LALR state with its
 * items and actions (in the manner of {@code bison -v}).
 *
 * <p>A conflict is explained by the items that compete and by a <em>shortest input</em> that reaches it, found by
 * {@link ShortestInputs}: a shortest-path search through the parser's states where moving over a non-terminal costs as
 * many terminals as the shortest string it can derive, so the result is the shortest there is, not merely the one
 * with the fewest grammar symbols. A {@code .} marks where the parser is; terminals are written as in the grammar, so
 * a literal such as {@code '.'} is quoted and cannot be mistaken for the marker.
 */
public final class LalrReportWriter {
    private static final int WIDTH = 100;

    private final Language language;
    private final LalrAnalysis analysis;
    private final ShortestInputs shortestInputs;
    private final ConflictExplainer explainer;
    private final StringBuilder out = new StringBuilder();

    /** One conflict, whichever kind: the terminals involved and the rules that could be reduced. */
    private record Conflict(int state, boolean shiftReduce, List<Integer> terminals, List<Integer> rules) {}

    private LalrReportWriter(Language language, LalrAnalysis analysis) {
        this.language = language;
        this.analysis = analysis;
        this.shortestInputs = new ShortestInputs(analysis);
        this.explainer = new ConflictExplainer(analysis);
    }

    /**
     * @param language the compiled grammar
     * @param analysis what the generator kept while building {@code language}'s parse table
     */
    public static String write(Language language, LalrAnalysis analysis) {
        return new LalrReportWriter(language, analysis).render();
    }

    private String render() {
        List<Conflict> conflicts = conflicts();

        out.append("LALR report for ").append(language.name()).append(' ').append(language.version()).append('\n');
        out.append("  ").append(language.symbols().size()).append(" symbols, ").append(language.rules().size())
                .append(" rules, ").append(language.lalrStates().size()).append(" LALR states\n\n");

        writeConflicts(conflicts);
        writeRules();
        for (LalrAnalysis.StateInfo state : analysis.states()) {
            writeState(state, conflicts);
        }
        return out.toString();
    }

    private List<Conflict> conflicts() {
        List<Conflict> conflicts = new ArrayList<>();
        for (LalrAnalysis.ShiftReduceConflict c : analysis.shiftReduceConflicts()) {
            conflicts.add(new Conflict(c.state(), true, List.of(c.terminal()), c.reduceRules()));
        }
        for (ReduceReduceChecker.Conflict c : ReduceReduceChecker.find(language.lalrStates())) {
            conflicts.add(new Conflict(c.state(), false, c.symbols(), c.rules()));
        }
        conflicts.sort(Comparator.comparingInt(Conflict::state).thenComparing(c -> !c.shiftReduce())
                .thenComparingInt(c -> c.terminals().get(0)));
        return conflicts;
    }

    private void writeConflicts(List<Conflict> conflicts) {
        long shiftReduce = conflicts.stream().filter(Conflict::shiftReduce).count();
        out.append("Conflicts\n");
        if (conflicts.isEmpty()) {
            out.append("  none\n\n");
            return;
        }
        out.append("  %d shift/reduce, %d reduce/reduce\n".formatted(shiftReduce, conflicts.size() - shiftReduce));
        out.append("  (a shift/reduce conflict is resolved by shifting; a reduce/reduce conflict is not resolved)\n\n");
        for (int i = 0; i < conflicts.size(); i++) {
            writeConflict(i + 1, conflicts.get(i));
        }
    }

    private void writeConflict(int number, Conflict conflict) {
        LalrAnalysis.StateInfo state = analysis.states().get(conflict.state());
        String kind = conflict.shiftReduce() ? "shift/reduce" : "reduce/reduce";
        List<String> terminals = conflict.terminals().stream().map(this::description).toList();

        out.append("Conflict %d: %s in state %d, on %s\n".formatted(number, kind, conflict.state(),
                terminals.size() == 1 ? terminals.get(0) : "any of " + String.join(", ", terminals)));

        if (conflict.shiftReduce()) {
            int terminal = conflict.terminals().get(0);
            out.append("  The parser can shift ").append(description(terminal)).append(" and go to state ")
                    .append(state.transitions().get(terminal)).append(", using\n");
            for (LalrAnalysis.Item item : state.items()) {
                if (symbolAfterMarker(item) == terminal) {
                    out.append("      rule ").append(item.ruleId()).append(": ").append(itemBody(item)).append('\n');
                }
            }
            out.append("  or reduce\n");
        } else {
            out.append("  The parser cannot tell which of these rules to reduce:\n");
        }
        for (int rule : conflict.rules()) {
            out.append("      rule ").append(rule).append(": ").append(ruleText(rule)).append('\n');
        }
        if (conflict.shiftReduce()) {
            out.append("  The parser shifts.\n");
        } else {
            out.append("  Goldie's parser reduces by rule ").append(firstReduction(conflict.state(), conflict.terminals().get(0)))
                    .append(", the first one listed for it; other engines may choose differently.\n");
        }

        String example = example(conflict.state(), conflict.terminals().get(0));
        if (example == null) {
            out.append("  No finite input reaches this state.\n");
        } else {
            out.append("  Shortest input that causes it:\n      ").append(example).append('\n');
            // an input in which the competing readings can really happen, and the two readings
            out.append(conflict.shiftReduce()
                    ? explainer.shiftReduce(conflict.state(), conflict.terminals().get(0), conflict.rules())
                    : explainer.reduceReduce(conflict.state(), conflict.terminals().get(0)));
        }
        out.append('\n');
    }

    private int firstReduction(int state, int terminal) {
        for (LalrAction action : language.lalrState(state).actions()) {
            if (action.type() == LalrActionType.REDUCE && action.symbolId() == terminal) {
                return action.target();
            }
        }
        throw new IllegalStateException("No reduction on " + terminal + " in state " + state);
    }

    private void writeRules() {
        out.append("Rules\n");
        for (int i = 0; i < language.rules().size(); i++) {
            out.append("  %3d  %s\n".formatted(i, ruleText(i)));
        }
        out.append('\n');
    }

    private void writeState(LalrAnalysis.StateInfo state, List<Conflict> conflicts) {
        out.append("State ").append(state.id()).append('\n');

        List<LalrAnalysis.Item> kernel = state.items().stream().filter(LalrAnalysis.Item::kernel).toList();
        List<LalrAnalysis.Item> closure = state.items().stream().filter(item -> !item.kernel()).toList();
        out.append("  Kernel items\n");
        kernel.forEach(item -> out.append("      ").append(itemText(item)).append('\n'));
        if (!closure.isEmpty()) {
            out.append("  Closure items\n");
            closure.forEach(item -> out.append("      ").append(itemText(item)).append('\n'));
        }

        writeActions(state);
        for (Conflict conflict : conflicts) {
            if (conflict.state() == state.id()) {
                out.append("  ! %s conflict on %s (see above)\n".formatted(conflict.shiftReduce() ? "shift/reduce" : "reduce/reduce",
                        conflict.terminals().stream().map(this::description).collect(Collectors.joining(", "))));
            }
        }
        out.append('\n');
    }

    private void writeActions(LalrAnalysis.StateInfo state) {
        List<LalrAction> actions = new ArrayList<>(language.lalrState(state.id()).actions());
        actions.sort(Comparator.comparingInt(LalrAction::symbolId));

        Map<Integer, List<Integer>> reduceLookaheads = new LinkedHashMap<>();
        List<LalrAction> shifts = new ArrayList<>();
        List<LalrAction> gotos = new ArrayList<>();
        boolean accept = false;
        for (LalrAction action : actions) {
            switch (action.type()) {
                case SHIFT -> shifts.add(action);
                case GOTO -> gotos.add(action);
                case REDUCE -> reduceLookaheads.computeIfAbsent(action.target(), k -> new ArrayList<>()).add(action.symbolId());
                case ACCEPT -> accept = true;
            }
        }
        if (actions.isEmpty()) {
            return;
        }
        out.append("  Actions\n");
        for (LalrAction shift : shifts) {
            out.append("      %-16s shift, and go to state %d\n".formatted(description(shift.symbolId()), shift.target()));
        }
        reduceLookaheads.forEach((rule, lookaheads) -> {
            out.append("      reduce by rule ").append(rule).append(": ").append(ruleText(rule)).append('\n');
            wrap("          when the next token is ", "              ", lookaheads.stream().map(this::description).toList());
        });
        if (accept) {
            out.append("      ").append(description(language.eofSymbolIndex())).append("  accept\n");
        }
        if (!gotos.isEmpty()) {
            out.append("  Gotos\n");
            for (LalrAction go : gotos) {
                out.append("      %-16s go to state %d\n".formatted(description(go.symbolId()), go.target()));
            }
        }
    }

    private void wrap(String firstLinePrefix, String continuationIndent, List<String> items) {
        StringBuilder line = new StringBuilder(firstLinePrefix);
        for (int i = 0; i < items.size(); i++) {
            String piece = items.get(i) + (i < items.size() - 1 ? "," : "");
            if (line.length() + piece.length() + 1 > WIDTH && line.length() > continuationIndent.length()) {
                out.append(line).append('\n');
                line = new StringBuilder(continuationIndent);
            } else if (i > 0) {
                line.append(' ');
            }
            line.append(piece);
        }
        out.append(line).append('\n');
    }

    private String description(int symbolId) {
        return SymbolDescriptions.of(analysis.symbols().get(symbolId));
    }

    private String ruleText(int ruleId) {
        Rule rule = analysis.rules().get(ruleId);
        StringBuilder sb = new StringBuilder(description(rule.symbolIndex())).append(" ::=");
        rule.subSymbolIndices().forEach(id -> sb.append(' ').append(description(id)));
        return sb.toString();
    }

    private String itemText(LalrAnalysis.Item item) {
        return "%5s  %s".formatted(item.ruleId() == analysis.startRuleId() ? "start" : item.ruleId(), itemBody(item));
    }

    private String itemBody(LalrAnalysis.Item item) {
        Rule rule = analysis.rules().get(item.ruleId());
        List<Integer> rhs = rule.subSymbolIndices();
        StringBuilder sb = new StringBuilder(description(rule.symbolIndex())).append(" ::=");
        for (int i = 0; i <= rhs.size(); i++) {
            if (i == item.marker()) {
                sb.append(" .");
            }
            if (i < rhs.size()) {
                sb.append(' ').append(description(rhs.get(i)));
            }
        }
        return sb.toString();
    }

    private int symbolAfterMarker(LalrAnalysis.Item item) {
        List<Integer> rhs = analysis.rules().get(item.ruleId()).subSymbolIndices();
        return item.marker() < rhs.size() ? rhs.get(item.marker()) : -1;
    }

    private String example(int state, int lookahead) {
        return shortestInputs.reaching(state).map(terminals -> {
            List<String> words = new ArrayList<>();
            terminals.forEach(terminal -> words.add(description(terminal)));
            words.add(".");
            words.add(description(lookahead));
            return String.join(" ", words);
        }).orElse(null);
    }
}
