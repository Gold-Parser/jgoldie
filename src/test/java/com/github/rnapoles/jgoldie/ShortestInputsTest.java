package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.grmc.Diagnostics;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.grmc.lalr.LalrAnalysis;
import com.github.rnapoles.jgoldie.grmc.lalr.LalrGenerator;
import com.github.rnapoles.jgoldie.grmc.lalr.ReduceReduceChecker;
import com.github.rnapoles.jgoldie.grmc.lalr.ShortestInputs;
import com.github.rnapoles.jgoldie.io.SourceReader;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Checks "shortest input" against the real parse tables: each input must drive the parser into the state, and no
 * shorter sequence of terminals may.
 */
class ShortestInputsTest {

    private static String grammar(String... lines) {
        return String.join("\n", lines) + "\n";
    }

    private static Language compile(String text) {
        return new GrammarCompiler().compile(text, "t.grm").language();
    }

    static LalrAnalysis analysisOf(Language language) {
        int terminals = 0;
        while (terminals < language.symbols().size() && language.symbol(terminals).type() != SymbolType.NON_TERMINAL) {
            terminals++;
        }
        return new LalrGenerator(language.symbols(), language.rules(), language.startSymbolIndex(), language.eofSymbolIndex(),
                terminals, false, new Diagnostics(), null, id -> "rule " + id, true).generate().analysis().orElseThrow();
    }

    private static Set<Integer> statesExamining(Language language, List<Integer> prefix, int lookahead) {
        List<Integer> input = new ArrayList<>(prefix);
        input.add(lookahead);
        Deque<Integer> stack = new ArrayDeque<>();
        stack.push(language.initialLalrState());
        Set<Integer> examined = new LinkedHashSet<>();

        int position = 0;
        while (position < input.size()) {
            int state = stack.peek();
            boolean atLookahead = position == input.size() - 1;
            if (atLookahead) {
                examined.add(state);
            }
            Optional<LalrAction> action = language.lalrState(state).actionFor(input.get(position));
            if (action.isEmpty()) {
                return atLookahead ? examined : null;
            }
            switch (action.get().type()) {
                case SHIFT -> {
                    stack.push(action.get().target());
                    position++;
                }
                case REDUCE -> {
                    Rule rule = language.rule(action.get().target());
                    for (int i = 0; i < rule.subSymbolIndices().size(); i++) {
                        stack.pop();
                    }
                    LalrAction go = language.lalrState(stack.peek()).actionFor(rule.symbolIndex()).orElseThrow();
                    assertEquals(LalrActionType.GOTO, go.type());
                    stack.push(go.target());
                }
                case ACCEPT -> {
                    return examined;
                }
                case GOTO -> throw new IllegalStateException("goto on a terminal");
            }
        }
        return examined;
    }

    private static List<Integer> terminalsOf(Language language) {
        List<Integer> terminals = new ArrayList<>();
        for (Symbol symbol : language.symbols()) {
            if (symbol.type() == SymbolType.TERMINAL) {
                terminals.add(symbol.id());
            }
        }
        return terminals;
    }

    private static boolean anyShorterSequenceReaches(Language language, int state, int lookahead, int maxLength) {
        List<Integer> alphabet = terminalsOf(language);
        List<List<Integer>> level = new ArrayList<>();
        level.add(List.of());
        for (int length = 0; length <= maxLength; length++) {
            for (List<Integer> sequence : level) {
                Set<Integer> examined = statesExamining(language, sequence, lookahead);
                if (examined != null && examined.contains(state)) {
                    return true;
                }
            }
            List<List<Integer>> next = new ArrayList<>();
            for (List<Integer> sequence : level) {
                for (int terminal : alphabet) {
                    List<Integer> longer = new ArrayList<>(sequence);
                    longer.add(terminal);
                    next.add(longer);
                }
            }
            level = next;
        }
        return false;
    }

    private static List<int[]> conflictsOf(Language language, LalrAnalysis analysis) {
        List<int[]> conflicts = new ArrayList<>();
        analysis.shiftReduceConflicts().forEach(c -> conflicts.add(new int[] {c.state(), c.terminal()}));
        ReduceReduceChecker.find(language.lalrStates()).forEach(c -> conflicts.add(new int[] {c.state(), c.symbols().get(0)}));
        return conflicts;
    }

    private static void checkConflictExamples(String name, Language language) {
        LalrAnalysis analysis = analysisOf(language);
        ShortestInputs shortest = new ShortestInputs(analysis);
        List<int[]> conflicts = conflictsOf(language, analysis);
        assertFalse(conflicts.isEmpty(), name + " should have conflicts");

        for (int[] conflict : conflicts) {
            int state = conflict[0];
            int lookahead = conflict[1];
            List<Integer> input = shortest.reaching(state).orElseThrow(() -> new AssertionError(name + ": no input for state " + state));

            Set<Integer> examined = statesExamining(language, input, lookahead);
            assertTrue(examined != null && examined.contains(state),
                    name + ": the example for state " + state + " does not reach it (examined " + examined + ")");
            if (!input.isEmpty()) {
                assertFalse(anyShorterSequenceReaches(language, state, lookahead, input.size() - 1),
                        name + ": a shorter input than " + input + " reaches state " + state);
            }
        }
    }

    @Test
    void danglingElse() {
        checkConflictExamples("dangling else", compile(grammar("\"Start Symbol\" = <Stmt>", "Id = {Letter}+",
                "<Stmt> ::= 'if' Id <Stmt> | 'if' Id <Stmt> 'else' <Stmt> | Id")));
    }

    @Test
    void ambiguousExpressions() {
        checkConflictExamples("expressions", compile(grammar("\"Start Symbol\" = <E>", "Id = {Letter}+",
                "<E> ::= <E> '+' <E> | <E> '*' <E> | '(' <E> ')' | Id")));
    }

    @Test
    void reduceReduce() {
        checkConflictExamples("reduce/reduce", compile(grammar("\"Start Symbol\" = <S>",
                "<S> ::= <A> | <B>", "<A> ::= 'x'", "<B> ::= 'x'")));
    }

    @Test
    void theBundledConflictGrammar() {
        checkConflictExamples("test-conflicts.grm", compile(SourceReader.readFile(TestLanguages.lang("test-conflicts.grm"))));
    }

    @Test
    void theFewestTokensBeatTheFewestSymbols() {
        Language language = compile(grammar("\"Case Sensitive\" = True", "\"Start Symbol\" = <S>",
                "<S> ::= <N> <T> 'y' | 'p' 'q' 'r' <T> 'y'",
                "<N> ::= 'a' 'b' 'c' 'd'",
                "<T> ::= 'x' | 'x' 'y'"));
        LalrAnalysis analysis = analysisOf(language);
        assertEquals(1, analysis.shiftReduceConflicts().size());
        int state = analysis.shiftReduceConflicts().get(0).state();

        List<Integer> input = new ShortestInputs(analysis).reaching(state).orElseThrow();
        assertEquals(List.of("p", "q", "r", "x"), input.stream().map(id -> language.symbol(id).name()).toList());
        checkConflictExamples("fewest tokens", language);
    }

    @Test
    void everyStateOfTheBundledGrammarsIsReachedByItsExample() {
        for (String name : List.of("calc", "tmpl", "grm", "grmp")) {
            Language language = new CgtLanguageLoader().load(TestLanguages.lang(name + ".cgt"));
            ShortestInputs shortest = new ShortestInputs(analysisOf(language));
            List<Integer> lookaheads = new ArrayList<>(terminalsOf(language));
            lookaheads.add(language.eofSymbolIndex());

            for (int state = 0; state < language.lalrStates().size(); state++) {
                List<Integer> input = shortest.reaching(state).orElseThrow(() -> new AssertionError("unreachable state in " + name));
                int target = state;
                boolean reached = lookaheads.stream().anyMatch(la -> {
                    Set<Integer> examined = statesExamining(language, input, la);
                    return examined != null && examined.contains(target);
                });
                assertTrue(reached, name + ": no lookahead lets " + input + " reach state " + state);
            }
        }
    }

    @Test
    void theStartStateNeedsNoInput() {
        ShortestInputs shortest = new ShortestInputs(analysisOf(compile(grammar("\"Start Symbol\" = <S>", "<S> ::= 'x'"))));
        assertEquals(Optional.of(List.of()), shortest.reaching(0));
    }

    @Test
    void aStateThatNeedsAnEndlessNonTerminalHasNoInput() {
        Language language = compile(grammar("\"Start Symbol\" = <S>", "<S> ::= 'a' | <Loop>", "<Loop> ::= <Loop> 'b'"));
        LalrAnalysis analysis = analysisOf(language);
        ShortestInputs shortest = new ShortestInputs(analysis);

        long unreachable = analysis.states().stream().filter(s -> shortest.reaching(s.id()).isEmpty()).count();
        assertTrue(unreachable >= 1, "the states after <Loop> have no finite input");
        assertTrue(shortest.reaching(0).isPresent());
    }
}
