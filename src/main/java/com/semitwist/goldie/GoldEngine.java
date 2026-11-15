package com.semitwist.goldie;

import com.semitwist.goldie.cgt.CgtLanguageLoader;
import com.semitwist.goldie.exception.LexException;
import com.semitwist.goldie.io.SourceReader;
import com.semitwist.goldie.lexer.DfaLexer;
import com.semitwist.goldie.lexer.LexResult;
import com.semitwist.goldie.lexer.Lexer;
import com.semitwist.goldie.model.Language;
import com.semitwist.goldie.parser.LalrParser;
import com.semitwist.goldie.parser.ParseTree;
import com.semitwist.goldie.parser.Parser;
import java.nio.file.Path;
import java.util.Objects;

/**
 * The main entry point (Facade): lex and parse source text according to a {@link Language}.
 * Engines are immutable and thread-safe.
 *
 * <pre>{@code
 * GoldEngine engine = GoldEngine.fromCgt(Path.of("lang/calc.cgt"));
 * ParseResult result = engine.parse("(1 + 2) * 3");
 * Token root = result.root();
 * }</pre>
 */
public final class GoldEngine {
    private final Language language;
    private final Lexer lexer;
    private final Parser parser;

    private GoldEngine(Language language, Lexer lexer, Parser parser) {
        this.language = Objects.requireNonNull(language, "language");
        this.lexer = Objects.requireNonNull(lexer, "lexer");
        this.parser = Objects.requireNonNull(parser, "parser");
    }

    public static GoldEngine of(Language language) {
        return new GoldEngine(language, new DfaLexer(), new LalrParser());
    }

    /** Use custom lexer / parser strategies, e.g. ones built with a custom {@code TokenFactory}. */
    public static GoldEngine of(Language language, Lexer lexer, Parser parser) {
        return new GoldEngine(language, lexer, parser);
    }

    public static GoldEngine fromCgt(Path cgtFile) {
        return of(new CgtLanguageLoader().load(cgtFile));
    }

    public Language language() {
        return language;
    }

    /** Tokenizes without parsing. Syntax errors are reported in the result rather than thrown. */
    public LexResult lex(String source, String filename) {
        return lexer.lex(language, source, filename);
    }

    public LexResult lex(String source) {
        return lex(source, "");
    }

    public LexResult lexFile(Path file) {
        return lex(SourceReader.readFile(file), file.toString());
    }

    /**
     * @throws LexException if the source contains untokenizable text
     * @throws com.semitwist.goldie.exception.ParseException on any other syntax error
     */
    public ParseResult parse(String source, String filename) {
        return parse(lex(source, filename));
    }

    public ParseResult parse(String source) {
        return parse(source, "");
    }

    public ParseResult parseFile(Path file) {
        return parse(lexFile(file));
    }

    /** Parses an already-lexed source. */
    public ParseResult parse(LexResult lexResult) {
        if (lexResult.hasErrors()) {
            throw new LexException(lexResult);
        }
        ParseTree tree = parser.parse(language, lexResult.tokens(), lexResult.filename());
        return new ParseResult(lexResult, tree);
    }
}
