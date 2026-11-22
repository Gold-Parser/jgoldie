package com.github.rnapoles.jgoldie.samples;

import com.github.rnapoles.jgoldie.GoldEngine;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.tools.Command;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** An interactive arithmetic calculator driven by {@code lang/calc.cgt}. */
public final class CalculatorSample implements Command {

    @Override public String name() { return "calc"; }
    @Override public String summary() { return "Sample: interactive calculator (uses lang/calc.cgt, or --lang <cgt>)"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        Path cgt = Path.of(args.size() == 2 && args.get(0).equals("--lang") ? args.get(1) : "lang/calc.cgt");
        out.println("Calculator");
        out.print("Loading language...");
        GoldEngine engine;
        try {
            engine = GoldEngine.fromCgt(cgt);
        } catch (GoldieException e) {
            out.println();
            err.println(e.getMessage());
            return 1;
        }
        out.println("done!");

        Calculator calculator = new Calculator(engine.language());
        out.println("Enter an arithmetic expression ('exit' to exit)");
        try (BufferedReader in = new BufferedReader(new InputStreamReader(System.in))) {
            while (true) {
                out.println();
                out.print("calculator>");
                out.flush();
                String line = in.readLine();
                if (line == null || line.trim().equalsIgnoreCase("exit")) {
                    return 0;
                }
                evaluateAndPrint(engine, calculator, line, out);
            }
        } catch (IOException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private static void evaluateAndPrint(GoldEngine engine, Calculator calculator, String line, PrintStream out) {
        try {
            double result = calculator.evaluate(engine.parse(line).root());
            out.println(String.format(Locale.ROOT, "%f", result));
        } catch (GoldieException e) {
            out.println(e.getMessage());
        }
    }
}
