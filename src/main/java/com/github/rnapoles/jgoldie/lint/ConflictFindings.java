package com.github.rnapoles.jgoldie.lint;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic.Severity;
import com.github.rnapoles.jgoldie.grmc.lalr.ConflictExplainer;
import com.github.rnapoles.jgoldie.grmc.lalr.ConflictExplainer.Brief;
import com.github.rnapoles.jgoldie.grmc.lalr.LalrAnalysis;
import com.github.rnapoles.jgoldie.grmc.lalr.ReduceReduceChecker;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Check;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Finding;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns each LALR conflict into a lint finding that names the shortest input causing it and the two competing
 * actions, instead of only a state number:
 * <pre>
 * shift/reduce conflict in state 5 on '+':
 *   after:   Number '+' Number
 *   shift:   &lt;E&gt; ::= &lt;E&gt; '+' . &lt;E&gt;      (keep reading '+')
 *   reduce:  &lt;E&gt; ::= &lt;E&gt; '+' &lt;E&gt; .      (finish &lt;E&gt; first)
 * </pre>
 * A finding is located on the definition of the non-terminal of the first rule involved, like the other findings.
 */
final class ConflictFindings {
    private ConflictFindings() {}

    static List<Finding> of(Language language, LalrAnalysis analysis) {
        ConflictExplainer explainer = new ConflictExplainer(analysis);
        List<Finding> findings = new ArrayList<>();
        for (LalrAnalysis.ShiftReduceConflict c : analysis.shiftReduceConflicts()) {
            findings.add(finding(language, analysis, explainer, c.state(), List.of(c.terminal()), c.reduceRules(), true));
        }
        for (ReduceReduceChecker.Conflict c : ReduceReduceChecker.find(language.lalrStates())) {
            findings.add(finding(language, analysis, explainer, c.state(), c.symbols(), c.rules(), false));
        }
        return findings;
    }

    private static Finding finding(Language language, LalrAnalysis analysis, ConflictExplainer explainer, int state,
                                   List<Integer> terminals, List<Integer> rules, boolean shiftReduce) {
        Brief brief = explainer.brief(state, terminals.get(0), rules, shiftReduce);
        StringBuilder text = new StringBuilder(shiftReduce ? "shift/reduce" : "reduce/reduce")
                .append(" conflict in state ").append(state).append(" on ")
                .append(String.join(", ", terminals.stream().map(t -> name(analysis, t)).toList())).append(':');
        if (brief.after() == null) {
            text.append("\n  (no finite input reaches this state)");
        } else {
            text.append("\n  after:   ").append(brief.after().isEmpty() ? "(nothing: at the start)" : brief.after());
            if (!brief.exact()) {
                text.append("\n           (LALR merged states, so this input only approximately leads here)");
            }
        }
        brief.shifts().forEach(s -> text.append("\n  shift:   ").append(s));
        brief.reduces().forEach(r -> text.append("\n  reduce:  ").append(r));
        if (shiftReduce) {
            text.append("\n  The parser shifts; the reduce is dropped.");
        } else {
            text.append("\n  The parser reduces by the first rule listed.");
        }
        int rule = rules.get(0);
        String head = analysis.symbols().get(analysis.rules().get(rule).symbolIndex()).name();
        return new Finding(Check.CONFLICT, Severity.WARNING, text.toString(), head, rule);
    }

    private static String name(LalrAnalysis analysis, int symbol) {
        return analysis.symbols().get(symbol).type() == SymbolType.EOF ? "(end of input)"
                : analysis.symbols().get(symbol).name();
    }
}
