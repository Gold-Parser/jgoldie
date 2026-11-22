package com.github.rnapoles.jgoldie.samples;

import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.token.NonTerminalToken;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;
import java.util.function.ToDoubleFunction;

/**
 * Evaluates parse trees of {@code lang/calc.cgt}. Each grammar rule is bound to a small evaluation
 * function (Strategy) in a table keyed by rule id, so supporting a new rule means registering one more
 * entry; the evaluation loop never changes (open/closed principle).
 */
public final class Calculator {
    private final Map<Integer, ToDoubleFunction<Token>> evaluators = new HashMap<>();

    public Calculator(Language lang) {
        passThrough(lang, "<Add Exp>", "<Mult Exp>");
        binary(lang, "<Add Exp>", "+", "<Mult Exp>", Double::sum);
        binary(lang, "<Add Exp>", "-", "<Mult Exp>", (a, b) -> a - b);

        passThrough(lang, "<Mult Exp>", "<Negate Exp>");
        binary(lang, "<Mult Exp>", "*", "<Negate Exp>", (a, b) -> a * b);
        binary(lang, "<Mult Exp>", "/", "<Negate Exp>", (a, b) -> a / b);

        passThrough(lang, "<Negate Exp>", "<Value>");
        unary(lang, "<Negate Exp>", "-", "<Value>", a -> -a);

        passThrough(lang, "<Value>", "Number");
        register(lang.ruleIdOf("<Value>", "(", "<Add Exp>", ")"), t -> evaluate(t.child(1)));
    }

    public double evaluate(Token token) {
        if (!(token instanceof NonTerminalToken)) {
            return Double.parseDouble(token.toString());
        }
        ToDoubleFunction<Token> evaluator = evaluators.get(token.ruleId());
        if (evaluator == null) {
            throw new IllegalStateException("Unhandled token: " + token.name());
        }
        return evaluator.applyAsDouble(token);
    }

    private void register(int ruleId, ToDoubleFunction<Token> evaluator) {
        evaluators.put(ruleId, evaluator);
    }

    private void passThrough(Language lang, String parent, String only) {
        register(lang.ruleIdOf(parent, only), t -> evaluate(t.child(0)));
    }

    private void binary(Language lang, String parent, String operator, String right, DoubleBinaryOperator op) {
        register(lang.ruleIdOf(parent, parent, operator, right),
                t -> op.applyAsDouble(evaluate(t.child(0)), evaluate(t.child(2))));
    }

    private void unary(Language lang, String parent, String operator, String operand, DoubleUnaryOperator op) {
        register(lang.ruleIdOf(parent, operator, operand), t -> op.applyAsDouble(evaluate(t.child(1))));
    }
}
