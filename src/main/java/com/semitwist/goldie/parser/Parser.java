package com.semitwist.goldie.parser;

import com.semitwist.goldie.model.Language;
import com.semitwist.goldie.token.Token;
import java.util.List;

/** Turns a token list into a parse tree (Strategy). Implementations must be stateless between calls. */
public interface Parser {

    /**
     * @param tokens   everything the lexer produced, including whitespace and comments (which are skipped)
     * @param filename used only for messages when no token is available
     * @throws com.semitwist.goldie.exception.ParseException on any syntax or internal error
     */
    ParseTree parse(Language language, List<Token> tokens, String filename);
}
