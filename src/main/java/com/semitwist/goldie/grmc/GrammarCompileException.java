package com.semitwist.goldie.grmc;

import com.semitwist.goldie.exception.GoldieException;
import java.util.List;

/** The grammar could not be compiled; {@link #diagnostics()} lists everything that was found. */
public class GrammarCompileException extends GoldieException {
    private static final long serialVersionUID = 1L;

    private final transient List<Diagnostic> diagnostics;

    public GrammarCompileException(String message, List<Diagnostic> diagnostics) {
        super(message);
        this.diagnostics = List.copyOf(diagnostics);
    }

    public List<Diagnostic> diagnostics() {
        return diagnostics;
    }
}
