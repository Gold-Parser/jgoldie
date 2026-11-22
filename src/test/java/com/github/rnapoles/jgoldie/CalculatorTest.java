package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.samples.Calculator;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;

class CalculatorTest {
    private final GoldEngine engine = GoldEngine.fromCgt(TestLanguages.lang("calc.cgt"));
    private final Calculator calculator = new Calculator(engine.language());

    private double calc(String expression) {
        return calculator.evaluate(engine.parse(expression).root());
    }

    @Test
    void evaluatesExpressions() {
        assertEquals(42, calc("42"));
        assertEquals(9, calc("(1 + 2) * 3"));
        assertEquals(7, calc("1 + 2 * 3"));
        assertEquals(2.5, calc("10 / 4"));
        assertEquals(10, calc("-(2+3) * -2"));
        assertEquals(-5, calc("2 - 7"));
        assertEquals(1, calc("((((1))))"));
    }

    @Test
    void respectsLeftAssociativity() {
        assertEquals(5, calc("10 - 3 - 2"));
        assertEquals(1, calc("8 / 4 / 2"));
    }

    @Test
    void divisionByZeroFollowsIeee() {
        assertTrue(Double.isInfinite(calc("1/0")));
    }

    @Test
    void evaluatesTheBundledSamples() throws Exception {
        assertEquals(9, calculator.evaluate(engine.parseFile(TestLanguages.lang("valid_sample1.calc")).root()));
        // 4*4*3 / 4 - (10 + 0) * -100
        assertEquals(1012, calculator.evaluate(engine.parseFile(TestLanguages.lang("valid_sample2.calc")).root()));
        assertEquals(42, calculator.evaluate(engine.parseFile(TestLanguages.lang("valid_sample3.calc")).root()));
        assertTrue(Files.exists(TestLanguages.lang("valid_sample1.calc")));
    }
}
