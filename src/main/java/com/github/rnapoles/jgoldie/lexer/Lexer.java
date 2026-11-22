package com.github.rnapoles.jgoldie.lexer;

import com.github.rnapoles.jgoldie.exception.InvalidUtfSequence;
import com.github.rnapoles.jgoldie.model.Language;

/** Turns source text into tokens (Strategy). Implementations must be stateless between calls. */
public interface Lexer {

    /**
     * @param filename used only for token positions and messages
     * @throws InvalidUtfSequence if the text contains an unpaired surrogate
     */
    LexResult lex(Language language, String source, String filename);
}
