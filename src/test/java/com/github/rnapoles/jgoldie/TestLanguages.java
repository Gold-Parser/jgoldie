package com.github.rnapoles.jgoldie;

import static com.github.rnapoles.jgoldie.model.SymbolType.COMMENT_END;
import static com.github.rnapoles.jgoldie.model.SymbolType.COMMENT_LINE;
import static com.github.rnapoles.jgoldie.model.SymbolType.COMMENT_START;
import static com.github.rnapoles.jgoldie.model.SymbolType.EOF;
import static com.github.rnapoles.jgoldie.model.SymbolType.ERROR;
import static com.github.rnapoles.jgoldie.model.SymbolType.TERMINAL;
import static com.github.rnapoles.jgoldie.model.SymbolType.WHITESPACE;

import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Symbol;
import java.nio.file.Path;
import java.util.List;

/** Hand-built languages for tests that need exact control over the DFA. */
final class TestLanguages {

    private TestLanguages() {}

    static Path lang(String file) {
        return Path.of("lang", file);
    }

    /**
     * Lexer-only language. Terminals: {@code ab}, {@code abcd}, {@code x}; whitespace; {@code !} starts a
     * line comment; {@code [} and {@code ]} delimit block comments.
     * The DFA path {@code a-b-c-d} makes "abcx" force a backtrack from state 3 to the accepted "ab".
     */
    static Language lexerOnly() {
        List<Symbol> symbols = List.of(
                new Symbol("EOF", EOF, 0), new Symbol("Error", ERROR, 1), new Symbol("Whitespace", WHITESPACE, 2),
                new Symbol("ab", TERMINAL, 3), new Symbol("abcd", TERMINAL, 4), new Symbol("x", TERMINAL, 5),
                new Symbol("!", COMMENT_LINE, 6), new Symbol("[", COMMENT_START, 7), new Symbol("]", COMMENT_END, 8));
        List<CharSet> sets = List.of(
                CharSet.of("a"), CharSet.of("b"), CharSet.of("c"), CharSet.of("d"),
                CharSet.of(" \t\r\n"), CharSet.of("!"), CharSet.of("x"), CharSet.of("["), CharSet.of("]"));
        List<DfaState> states = List.of(
                new DfaState(false, -1, List.of(edge(0, 1), edge(4, 6), edge(5, 7), edge(6, 8), edge(7, 9), edge(8, 10))),
                new DfaState(false, -1, List.of(edge(1, 2))),
                new DfaState(true, 3, List.of(edge(2, 3))),
                new DfaState(false, -1, List.of(edge(3, 4))),
                new DfaState(true, 4, List.of()),
                new DfaState(false, -1, List.of()), // unused
                new DfaState(true, 2, List.of(edge(4, 6))),
                new DfaState(true, 6, List.of()),
                new DfaState(true, 5, List.of()),
                new DfaState(true, 7, List.of()),
                new DfaState(true, 8, List.of()));
        return new Language.Builder().name("lexer-only").symbols(symbols).charSets(sets).dfaStates(states).build();
    }

    private static DfaEdge edge(int charSet, int target) {
        return new DfaEdge(charSet, target);
    }
}
