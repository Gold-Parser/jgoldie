package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import java.util.List;

/** Renders rules for messages, e.g. {@code <Value> ::= ( <Add Exp> )}. */
final class RuleText {

    private RuleText() {}

    static String of(List<Symbol> symbols, List<Rule> rules, int ruleId) {
        Rule rule = rules.get(ruleId);
        StringBuilder sb = new StringBuilder(symbols.get(rule.symbolIndex()).name()).append(" ::=");
        rule.subSymbolIndices().forEach(id -> sb.append(' ').append(symbols.get(id).name()));
        return sb.toString();
    }
}
