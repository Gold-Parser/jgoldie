package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.exception.InvalidUtfSequence;
import com.github.rnapoles.jgoldie.lexer.DfaLexer;
import com.github.rnapoles.jgoldie.lexer.LexResult;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.CommentMode;
import com.github.rnapoles.jgoldie.token.TerminalToken;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class DfaLexerTest {
    private final Language lang = TestLanguages.lexerOnly();
    private final DfaLexer lexer = new DfaLexer();

    private LexResult lex(String source) {
        return lexer.lex(lang, source, "t.txt");
    }

    /** Compact "name:text" rendering of every token, e.g. {@code ab:ab Whitespace:_ EOF:}. */
    private static String describe(LexResult result) {
        return result.tokens().stream()
                .map(t -> t.name() + ":" + ((TerminalToken) t).content().replace(" ", "_").replace("\n", "\\n").replace("\r", "\\r"))
                .collect(Collectors.joining(" "));
    }

    @Test
    void emptySourceYieldsOnlyEof() {
        LexResult result = lex("");
        assertEquals(1, result.tokens().size());
        Token eof = result.tokens().get(0);
        assertEquals(SymbolType.EOF, eof.type());
        assertEquals(1, eof.line());
        assertEquals(1, eof.column());
        assertFalse(result.hasErrors());
    }

    @Test
    void tokenizesTerminalsAndWhitespace() {
        assertEquals("ab:ab Whitespace:_ abcd:abcd Whitespace:_ x:x EOF:", describe(lex("ab abcd x")));
    }

    @Test
    void prefersTheLongestMatch() {
        assertEquals("abcd:abcd EOF:", describe(lex("abcd")));
    }

    @Test
    void backtracksToTheLastAcceptingState() {
        // The DFA walks a-b-c, gets stuck on 'x', and must fall back to "ab".
        LexResult result = lex("abcx");
        assertEquals("ab:ab Error:c x:x EOF:", describe(result));
        assertEquals(1, result.errors().size());
        assertEquals("t.txt(1:3): Syntax Error: 'c'", result.errors().get(0).toString());
    }

    @Test
    void backtracksWhenTheSourceEndsMidToken() {
        assertEquals("ab:ab Error:c EOF:", describe(lex("abc")));
    }

    @Test
    void anIncompletePrefixWithNoAcceptStateIsAnError() {
        assertEquals("Error:a EOF:", describe(lex("a")));
        // 'a' then '?' : prefix + offending character become one error token.
        assertEquals("Error:a? EOF:", describe(lex("a?")));
    }

    @Test
    void adjacentErrorsAreMerged() {
        LexResult result = lex("??? x");
        assertEquals("Error:??? Whitespace:_ x:x EOF:", describe(result));
        assertEquals(1, result.errors().size());
        assertEquals(1, result.errors().get(0).column());
    }

    @Test
    void tracksLinesAndColumnsAcrossAllLineEndingStyles() {
        LexResult result = lex("x\n  x\r\nx\rx");
        List<Token> xs = result.tokens().stream().filter(t -> t.name().equals("x")).toList();
        assertEquals(List.of(1, 2, 3, 4), xs.stream().map(Token::line).toList());
        assertEquals(List.of(1, 3, 1, 1), xs.stream().map(Token::column).toList());
    }

    @Test
    void aTokenEndingJustBeforeANewlineIsOnItsOwnLine() {
        // Regression: the original D lexer attributed such tokens to the following line.
        LexResult result = lex("x\nx");
        assertEquals(1, result.tokens().get(0).line());
        assertEquals(2, result.tokens().get(2).line());
    }

    @Test
    void recordsSourceIndices() {
        LexResult result = lex("ab x");
        Token x = result.tokens().get(2);
        assertEquals(3, x.srcIndexStart());
        assertEquals(4, x.srcIndexEnd());
        assertEquals(1, x.srcLength());
        assertEquals("x", result.source().substring(x.srcIndexStart(), x.srcIndexEnd()));
    }

    @Test
    void lineCommentModeEndsAtTheLineBreak() {
        LexResult result = lex("! x\nab");
        List<CommentMode> modes = result.tokens().stream().map(Token::commentMode).toList();
        // !  ' '  x  '\n'  ab  EOF
        assertEquals(List.of(CommentMode.NONE, CommentMode.LINE, CommentMode.LINE, CommentMode.LINE,
                CommentMode.NONE, CommentMode.NONE), modes);
    }

    @Test
    void blockCommentModeSpansLinesUntilTheEndMarker() {
        LexResult result = lex("[ x\nab ] ab");
        List<CommentMode> modes = result.tokens().stream()
                .filter(t -> t.type() != SymbolType.WHITESPACE).map(Token::commentMode).toList();
        // [  x  ab  ]  ab  EOF
        assertEquals(List.of(CommentMode.NONE, CommentMode.BLOCK, CommentMode.BLOCK, CommentMode.BLOCK,
                CommentMode.NONE, CommentMode.NONE), modes);
    }

    @Test
    void errorsInsideCommentsAreNotReported() {
        LexResult result = lex("[ ?? ] ! ??\nab");
        assertFalse(result.hasErrors(), result.errors().toString());
        assertTrue(result.tokens().stream().anyMatch(t -> t.type() == SymbolType.ERROR));
    }

    @Test
    void errorsOutsideCommentsAreStillReportedAfterAComment() {
        assertTrue(lex("[ ]?").hasErrors());
        assertTrue(lex("!\n?").hasErrors());
    }

    @Test
    void unpairedSurrogateIsInvalidUtf() {
        InvalidUtfSequence e = assertThrows(InvalidUtfSequence.class, () -> lex("x\n x\uD800"));
        assertEquals("t.txt(2:3): Invalid UTF Sequence", e.getMessage());
        assertThrows(InvalidUtfSequence.class, () -> lex("\uDC00"));
    }

    @Test
    void supplementaryCharactersAreSingleCharacters() {
        LexResult result = lex("\uD83D\uDE00x");
        assertEquals(2, result.tokens().get(0).srcLength()); // one error token holding both UTF-16 units
        assertEquals(1, result.errors().size());
        assertEquals("\uD83D\uDE00", result.errors().get(0).content());
    }

    @Test
    void printableContentStripsControlCharacters() {
        LexResult result = lex("?\u0001?");
        assertEquals("??", result.errors().get(0).printableContent());
    }

    @Test
    void lexingIsRepeatableAndIndependent() {
        assertEquals(describe(lex("ab x")), describe(lex("ab x")));
        assertEquals("x:x EOF:", describe(lex("x")));
    }
}
