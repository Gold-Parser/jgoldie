package com.github.rnapoles.jgoldie;

import com.github.rnapoles.jgoldie.exception.ParseException;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.Token;
import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.diagnostic.SyntaxDiagnostics;
import com.github.rnapoles.jgoldie.exception.LexException;
import com.github.rnapoles.jgoldie.io.SourceReader;
import com.github.rnapoles.jgoldie.lexer.DfaLexer;
import com.github.rnapoles.jgoldie.lexer.LexResult;
import com.github.rnapoles.jgoldie.lexer.Lexer;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.parser.LalrParser;
import com.github.rnapoles.jgoldie.parser.ParseTree;
import com.github.rnapoles.jgoldie.parser.Parser;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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
     * @throws ParseException on any other syntax error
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

    /**
     * Lexes and parses without throwing on bad input, and reports every problem found: untokenizable text, and
     * as many syntax errors as the parser can find by recovering after each one (see
     * {@link LalrParser#parseRecovering}). Each problem is a {@link Diagnostic} with its position, what the parser
     * expected, and where possible a suggested repair.
     */
    public ParseReport check(String source, String filename) {
        return check(lex(source, filename));
    }

    public ParseReport check(String source) {
        return check(source, "");
    }

    public ParseReport checkFile(Path file) {
        return check(lexFile(file));
    }

    /** Checks an already-lexed source. */
    public ParseReport check(LexResult lexResult) {
        List<Diagnostic> diagnostics = new ArrayList<>(SyntaxDiagnostics.fromLexing(lexResult));
        var outcome = parser.parseRecovering(language, lexResult.tokens(), lexResult.filename());
        // The parser never sees untokenizable text, so an error right behind one is most likely its effect.
        boolean hadLexErrors = !diagnostics.isEmpty();
        for (Diagnostic d : outcome.diagnostics()) {
            if (!(hadLexErrors && followsInvalidText(lexResult.tokens(), d))) {
                diagnostics.add(d);
            }
        }
        diagnostics.sort(Comparator.comparingInt((Diagnostic d) -> d.span().offset()));
        ParseTree tree = diagnostics.isEmpty() ? outcome.tree() : null;
        return new ParseReport(lexResult, tree, diagnostics);
    }

    /** True if untokenizable text lies between the token before {@code d} and {@code d} itself. */
    private static boolean followsInvalidText(List<Token> tokens, Diagnostic d) {
        int at = d.span().offset();
        for (int i = tokens.size() - 1; i >= 0; i--) {
            var token = tokens.get(i);
            if (token.offset() >= at && d.kind() != Diagnostic.Kind.UNEXPECTED_EOF) {
                continue;
            }
            if (token.type() == SymbolType.ERROR) {
                return true;
            }
            if (token.type() == SymbolType.TERMINAL) {
                return false;
            }
        }
        return false;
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
