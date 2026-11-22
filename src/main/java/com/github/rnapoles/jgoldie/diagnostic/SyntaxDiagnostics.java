package com.github.rnapoles.jgoldie.diagnostic;

import com.github.rnapoles.jgoldie.exception.UnexpectedEofException;
import com.github.rnapoles.jgoldie.exception.UnexpectedTokenException;
import com.github.rnapoles.jgoldie.lexer.LexResult;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.CommentMode;
import com.github.rnapoles.jgoldie.token.SourceSpan;
import com.github.rnapoles.jgoldie.token.TerminalToken;
import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.token.TokenToStringMode;
import java.util.ArrayList;
import java.util.List;

/** Builds the {@link Diagnostic}s for the problems the lexer and the parser find. */
public final class SyntaxDiagnostics {

    private SyntaxDiagnostics() {}

    /** One diagnostic for each stretch of text the lexer could not tokenize. */
    public static List<Diagnostic> fromLexing(LexResult lexed) {
        List<Diagnostic> result = new ArrayList<>();
        for (Token token : lexed.tokens()) {
            if (token.type() == SymbolType.ERROR && token.commentMode() == CommentMode.NONE) {
                String text = token.toString(TokenToStringMode.FULL);
                result.add(new Diagnostic(Diagnostic.Severity.ERROR, Diagnostic.Kind.INVALID_TOKEN,
                        "Syntax Error: '" + Messages.oneLine(text) + "'", token.span(), text, List.of(), null));
            }
        }
        return result;
    }

    /**
     * The parser met {@code token}, which it has no action for.
     *
     * @param expected   what it would have accepted (see {@link Diagnostic#expected()})
     * @param suggestion a repair, or null
     */
    public static Diagnostic unexpectedToken(Token token, List<String> expected, Diagnostic.Suggestion suggestion) {
        boolean eof = token.type() == SymbolType.EOF;
        String found = eof ? "" : token.toString(TokenToStringMode.FULL);
        StringBuilder message = new StringBuilder(eof
                ? "Unexpected end of input"
                : "Unexpected %s: '%s'".formatted(token.name(), found));
        if (!expected.isEmpty()) {
            message.append(". Expected: ").append(String.join(", ", expected));
        }
        return new Diagnostic(Diagnostic.Severity.ERROR,
                eof ? Diagnostic.Kind.UNEXPECTED_EOF : Diagnostic.Kind.UNEXPECTED_TOKEN,
                message.toString(), token.span(), found, expected, suggestion);
    }

    /** The diagnostic for an {@link UnexpectedTokenException} thrown by a parser that does not recover. */
    public static Diagnostic from(UnexpectedTokenException e) {
        return unexpectedToken(e.token(), e.expected(), null);
    }

    /**
     * The input ended inside a comment.
     *
     * @param tokens all tokens of the source; the last comment opener among them is the one left open
     */
    public static Diagnostic unterminatedComment(List<Token> tokens, String filename) {
        Token opener = null;
        for (Token token : tokens) {
            if (token.type() == SymbolType.COMMENT_START || token.type() == SymbolType.COMMENT_LINE) {
                opener = token;
            }
        }
        SourceSpan span = opener != null ? opener.span()
                : new SourceSpan(filename, 1, 1, 0, 0);
        String found = opener instanceof TerminalToken t ? t.content() : "";
        return new Diagnostic(Diagnostic.Severity.ERROR, Diagnostic.Kind.UNTERMINATED,
                "Unexpected end of file: this comment is never closed", span, found, List.of(), null);
    }

    /** The diagnostic for an {@link UnexpectedEofException}, for which the tokens tell where it happened. */
    public static Diagnostic from(UnexpectedEofException e, List<Token> tokens, String filename) {
        return unterminatedComment(tokens, filename);
    }
}
