package com.semitwist.goldie;

import com.semitwist.goldie.diagnostic.Diagnostic;
import com.semitwist.goldie.lexer.LexResult;
import com.semitwist.goldie.parser.ParseTree;
import com.semitwist.goldie.token.Token;
import java.util.List;

/**
 * The outcome of {@link GoldEngine#check}: every problem found in a source, in the order they occur in the text,
 * and the parse tree if there were none.
 *
 * @param lexResult   all tokens, including the error tokens
 * @param tree        the parse tree, or {@code null} if there were errors
 * @param diagnostics lexing and parsing problems together, sorted by position
 */
public record ParseReport(LexResult lexResult, ParseTree tree, List<Diagnostic> diagnostics) {
    public ParseReport {
        diagnostics = List.copyOf(diagnostics);
    }

    /** True if the source is valid. */
    public boolean succeeded() {
        return tree != null && diagnostics.stream().noneMatch(Diagnostic::isError);
    }

    public long errorCount() {
        return diagnostics.stream().filter(Diagnostic::isError).count();
    }

    /** The root of the parse tree. @throws IllegalStateException if the source had errors */
    public Token root() {
        if (tree == null) {
            throw new IllegalStateException("The source has errors, so there is no parse tree.");
        }
        return tree.root();
    }

    /** The original source text; positions refer to it. */
    public String source() {
        return lexResult.source();
    }
}
