package com.github.rnapoles.jgoldie.model;

import java.util.ArrayList;
import java.util.List;

/** Checks that every index stored in a {@link Language}'s tables points at something that exists. */
public final class LanguageValidator {

    private LanguageValidator() {}

    /** @return human-readable problems; empty if the language is structurally sound */
    public static List<String> validate(Language lang) {
        List<String> problems = new ArrayList<>();
        int symbolCount = lang.symbols().size();
        int ruleCount = lang.rules().size();

        for (int i = 0; i < symbolCount; i++) {
            if (lang.symbol(i).id() != i) {
                problems.add("Symbol #%d has mismatched id %d".formatted(i, lang.symbol(i).id()));
            }
        }
        check(problems, "start symbol", lang.startSymbolIndex(), symbolCount);
        check(problems, "initial DFA state", lang.initialDfaState(), lang.dfaStates().size());
        check(problems, "initial LALR state", lang.initialLalrState(), lang.lalrStates().size());

        for (int i = 0; i < ruleCount; i++) {
            Rule rule = lang.rule(i);
            check(problems, "rule #%d symbol".formatted(i), rule.symbolIndex(), symbolCount);
            for (int sub : rule.subSymbolIndices()) {
                check(problems, "rule #%d sub-symbol".formatted(i), sub, symbolCount);
            }
        }
        for (int i = 0; i < lang.dfaStates().size(); i++) {
            DfaState state = lang.dfaState(i);
            if (state.accept()) {
                check(problems, "DFA state #%d accept symbol".formatted(i), state.acceptSymbolIndex(), symbolCount);
            }
            for (DfaEdge edge : state.edges()) {
                check(problems, "DFA state #%d char set".formatted(i), edge.charSetIndex(), lang.charSets().size());
                check(problems, "DFA state #%d target".formatted(i), edge.targetStateIndex(), lang.dfaStates().size());
            }
        }
        for (int i = 0; i < lang.lalrStates().size(); i++) {
            for (LalrAction action : lang.lalrState(i).actions()) {
                check(problems, "LALR state #%d action symbol".formatted(i), action.symbolId(), symbolCount);
                switch (action.type()) {
                    case SHIFT, GOTO -> check(problems, "LALR state #%d %s target".formatted(i, action.type().displayName()),
                            action.target(), lang.lalrStates().size());
                    case REDUCE -> check(problems, "LALR state #%d reduce rule".formatted(i), action.target(), ruleCount);
                    case ACCEPT -> { }
                }
            }
        }
        return problems;
    }

    private static void check(List<String> problems, String what, int index, int size) {
        if (index < 0 || index >= size) {
            problems.add("Invalid %s: %d (expected 0..%d)".formatted(what, index, size - 1));
        }
    }
}
