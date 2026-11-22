package com.github.rnapoles.jgoldie.parser;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import java.util.List;

/**
 * What a parse that keeps going after an error found: all the problems, and the tree if there were none.
 *
 * <p>A tree is only returned for input without errors. After a repair (a token skipped, or one assumed to be
 * missing) the tree would not describe the text, so none is built.
 */
public record ParseOutcome(ParseTree tree, List<Diagnostic> diagnostics) {
    public ParseOutcome {
        diagnostics = List.copyOf(diagnostics);
    }

    public boolean succeeded() {
        return diagnostics.stream().noneMatch(Diagnostic::isError) && tree != null;
    }
}
