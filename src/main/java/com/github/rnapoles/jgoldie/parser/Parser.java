package com.github.rnapoles.jgoldie.parser;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.diagnostic.SyntaxDiagnostics;
import com.github.rnapoles.jgoldie.exception.ParseException;
import com.github.rnapoles.jgoldie.exception.UnexpectedEofException;
import com.github.rnapoles.jgoldie.exception.UnexpectedTokenException;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.List;

/** Turns a token list into a parse tree (Strategy). Implementations must be stateless between calls. */
public interface Parser {

    /**
     * @param tokens   everything the lexer produced, including whitespace and comments (which are skipped)
     * @param filename used only for messages when no token is available
     * @throws ParseException on any syntax or internal error
     */
    ParseTree parse(Language language, List<Token> tokens, String filename);

    /**
     * Like {@link #parse}, but reports problems as diagnostics instead of throwing, and tries to carry on after
     * an error so that several can be reported. This default stops at the first error; {@link LalrParser}
     * recovers.
     */
    default ParseOutcome parseRecovering(Language language, List<Token> tokens, String filename) {
        try {
            return new ParseOutcome(parse(language, tokens, filename), List.of());
        } catch (UnexpectedTokenException e) {
            return new ParseOutcome(null, List.<Diagnostic>of(SyntaxDiagnostics.from(e)));
        } catch (UnexpectedEofException e) {
            return new ParseOutcome(null, List.<Diagnostic>of(SyntaxDiagnostics.from(e, tokens, filename)));
        }
    }
}
