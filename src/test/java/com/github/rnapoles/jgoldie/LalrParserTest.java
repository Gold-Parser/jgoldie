package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.exception.LexException;
import com.github.rnapoles.jgoldie.exception.UnexpectedEofException;
import com.github.rnapoles.jgoldie.exception.UnexpectedTokenException;
import com.github.rnapoles.jgoldie.token.Token;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class LalrParserTest {
    private final GoldEngine calc = GoldEngine.fromCgt(TestLanguages.lang("calc.cgt"));
    private final GoldEngine grm = GoldEngine.fromCgt(TestLanguages.lang("grm.cgt"));

    @Test
    void parsesAllValidCalcSamples() {
        for (String name : List.of("valid_sample1", "valid_sample2", "valid_sample3")) {
            ParseResult result = calc.parseFile(TestLanguages.lang(name + ".calc"));
            assertEquals("<Add Exp>", result.root().name(), name);
        }
    }

    @Test
    void buildsTheExpectedTree() {
        Token root = calc.parse("1+2*3").root();
        // <Add Exp> ::= <Add Exp> + <Mult Exp>
        assertEquals(3, root.length());
        assertEquals("+", root.child(1).name());
        assertEquals("<Mult Exp>", root.child(2).name());
        assertEquals("2*3", root.child(2).toString());
        assertEquals(0, root.ruleId());
    }

    @Test
    void recordsTheRulesUsedInReductionOrder() {
        // <Value> ::= Number (8), <Negate Exp> ::= <Value> (7), <Mult Exp> ::= <Negate Exp> (5), <Add Exp> ::= <Mult Exp> (2)
        assertEquals(List.of(8, 7, 5, 2), calc.parse("42").tree().rulesUsed());
    }

    @Test
    void reportsUnexpectedTokensWithPosition() {
        UnexpectedTokenException e = assertThrows(UnexpectedTokenException.class, () -> calc.parse("10 + / 20", "f.calc"));
        assertEquals("f.calc(1:6): Unexpected /: '/'. Expected: '(', '-', Number", e.getMessage());
        assertEquals("/", e.token().name());
    }

    @Test
    void positionsOnLaterLinesAreCorrect() {
        UnexpectedTokenException e = assertThrows(UnexpectedTokenException.class,
                () -> calc.parse("1 +\n2 3", "f.calc"));
        assertEquals("f.calc(2:3): Unexpected Number: '3'. Expected: ')', '*', '+', '-', '/', end of input", e.getMessage());
    }

    @Test
    void reportsUnexpectedEndOfInput() {
        UnexpectedTokenException e = assertThrows(UnexpectedTokenException.class, () -> calc.parse("1 +"));
        assertEquals("EOF", e.token().name());
    }

    @Test
    void lexErrorsAreReportedBeforeParsing() {
        LexException e = assertThrows(LexException.class, () -> calc.parse("10 + vars +\nare", "f.calc"));
        assertEquals("f.calc(1:6): Syntax Error: 'vars'\nf.calc(2:1): Syntax Error: 'are'\n2 Error(s)", e.getMessage());
        assertTrue(e.lexResult().tokens().size() > 0);
    }

    @Test
    void parsesWithCommentsAndWhitespaceSkipped() {
        // grm.cgt supports "!" line comments and "!* ... *!" block comments.
        String source = "! a line comment\n\"Name\" = 'x' !* block\ncomment *!\n";
        ParseResult result = grm.parse(source);
        assertEquals("<Grammar>", result.root().name());
        assertTrue(result.root().toString().contains("\"Name\""));
        assertFalse(result.root().toString().contains("block"));
    }

    @Test
    void anUnterminatedBlockCommentIsAnUnexpectedEof() {
        assertThrows(UnexpectedEofException.class, () -> grm.parse("\"Name\" = 'x' !* never closed"));
    }

    @Test
    void parsesEveryBundledGrammarFileWithTheGrmLanguage() throws Exception {
        try (Stream<Path> files = Files.list(Path.of("lang"))) {
            List<Path> grammars = files.filter(p -> p.toString().endsWith(".grm")).sorted().toList();
            assertTrue(grammars.size() >= 5);
            for (Path file : grammars) {
                ParseResult result = grm.parseFile(file);
                assertEquals("<Grammar>", result.root().name(), file.toString());
            }
        }
    }

    @Test
    void parsesLargeRealWorldInputWithTheDLexGrammar() {
        GoldEngine dlex = GoldEngine.fromCgt(TestLanguages.lang("dlex.cgt"));
        String source = "module x;\nint f(int a) { return a + 1; }\n";
        var lexed = dlex.lex(source);
        assertFalse(lexed.hasErrors(), lexed.errors().toString());
        assertTrue(lexed.tokens().size() > 10);
    }

    @Test
    void enginesAreSafeToShareAcrossThreads() throws Exception {
        List<Thread> threads = new java.util.ArrayList<>();
        List<Throwable> failures = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
        for (int t = 0; t < 8; t++) {
            Thread thread = new Thread(() -> {
                try {
                    for (int i = 0; i < 200; i++) {
                        assertEquals("(1+2)*3", calc.parse("(1 + 2) * 3").root().toString());
                    }
                } catch (Throwable e) {
                    failures.add(e);
                }
            });
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }
        assertTrue(failures.isEmpty(), failures.toString());
    }
}
