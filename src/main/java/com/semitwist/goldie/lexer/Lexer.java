package com.semitwist.goldie.lexer;

import com.semitwist.goldie.model.Language;

/** Turns source text into tokens (Strategy). Implementations must be stateless between calls. */
public interface Lexer {

    /**
     * @param filename used only for token positions and messages
     * @throws com.semitwist.goldie.exception.InvalidUtfSequence if the text contains an unpaired surrogate
     */
    LexResult lex(Language language, String source, String filename);
}
