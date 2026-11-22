package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.token.TokenToStringMode;
import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.cgt.CgtWriter;
import com.github.rnapoles.jgoldie.exception.LexException;
import com.github.rnapoles.jgoldie.exception.ParseException;
import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.CompilerOptions;
import com.github.rnapoles.jgoldie.grmc.Diagnostic;
import com.github.rnapoles.jgoldie.grmc.GrammarCompileException;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.io.SourceReader;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class GrammarCompilerTest {

    /** A grammar file: the given lines, each ended by a newline. */
    private static String grammar(String... lines) {
        return String.join("\n", lines) + "\n";
    }

    private static CompilationResult compile(String text) {
        return new GrammarCompiler().compile(text, "t.grm");
    }

    private static GoldEngine engine(String text) {
        return GoldEngine.of(compile(text).language());
    }

    private static String errorOf(String text) {
        return assertThrows(GrammarCompileException.class, () -> compile(text)).getMessage();
    }

    private static List<String> warningsOf(String text) {
        return compile(text).diagnostics().all().stream().map(Diagnostic::message).toList();
    }

    /** "name:text" for every significant token, e.g. {@code [Id:abc, =:=]}. */
    private static List<String> tokens(GoldEngine engine, String source) {
        return engine.lex(source).tokens().stream()
                .filter(t -> t.type() != SymbolType.WHITESPACE && t.type() != SymbolType.EOF)
                .map(t -> t.name() + ":" + t.toString(TokenToStringMode.FULL))
                .collect(Collectors.toList());
    }

    private static final String MINI = grammar(
            "\"Name\" = 'Mini'",
            "\"Start Symbol\" = <S>",
            "Id = {Letter}+",
            "Num = {Digit}+",
            "<S> ::= Id '=' Num");

    // ---- basics ----------------------------------------------------------------------------------

    @Test
    void compilesAndParsesASimpleGrammar() {
        CompilationResult result = compile(MINI);
        assertEquals("Mini", result.language().name());
        assertTrue(result.diagnostics().all().isEmpty());

        Token root = GoldEngine.of(result.language()).parse("abc = 42").root();
        assertEquals("<S>", root.name());
        assertEquals(List.of("Id", "=", "Num"), root.children().stream().map(Token::name).toList());
    }

    @Test
    void carriesMetadataIntoTheLanguage() {
        Language language = compile(grammar(
                "\"Name\" = 'N'", "\"Version\" = '1.5'", "\"Author\" = 'Me'", "\"About\" = 'Something'",
                "\"Start Symbol\" = <S>", "<S> ::= 'x'")).language();
        assertEquals("N", language.name());
        assertEquals("1.5", language.version());
        assertEquals("Me", language.author());
        assertEquals("Something", language.about());
        assertEquals("t.grm", language.filename());
    }

    @Test
    void startSymbolMayBeGivenWithoutAngleBrackets() {
        Language language = compile(grammar("\"Start Symbol\" = S", "<S> ::= 'x'")).language();
        assertEquals("<S>", language.startSymbol().name());
    }

    @Test
    void compilingIsDeterministic() {
        Language first = compile(MINI).language();
        Language second = compile(MINI).language();
        assertEquals(first.symbols(), second.symbols());
        assertEquals(first.rules(), second.rules());
        assertEquals(first.charSets(), second.charSets());
        assertEquals(first.dfaStates(), second.dfaStates());
        assertEquals(first.lalrStates(), second.lalrStates());
    }

    @Test
    void compiledLanguageSurvivesAWriteAndReload() {
        Language compiled = compile(MINI).language();
        Language reloaded = new CgtLanguageLoader().load(CgtWriter.toBytes(compiled), "x.cgt");
        assertEquals(compiled.symbols(), reloaded.symbols());
        assertEquals(compiled.dfaStates(), reloaded.dfaStates());
        assertEquals(compiled.lalrStates(), reloaded.lalrStates());
        assertEquals("<S>", GoldEngine.of(reloaded).parse("a=1").root().name());
    }

    @Test
    void symbolOrderIsEofErrorWhitespaceTerminalsThenNonTerminals() {
        Language language = compile(MINI).language();
        assertEquals("EOF", language.symbol(0).name());
        assertEquals("Error", language.symbol(1).name());
        assertEquals("Whitespace", language.symbol(2).name());
        List<String> rest = language.symbols().subList(3, language.symbols().size()).stream()
                .map(s -> s.name()).toList();
        assertEquals(List.of("=", "Id", "Num", "<S>"), rest);
    }

    @Test
    void goldCompatibilityReproducesTheCalcCgtCompiledByTheRealGoldBuilderByteForByte() throws Exception {
        byte[] original;
        try (var in = GrammarCompilerTest.class.getResourceAsStream("/gold-compiled/calc-gold.cgt")) {
            original = in.readAllBytes();
        }
        String text = SourceReader.readFile(java.nio.file.Path.of("lang/calc.grm"));
        Language language = new GrammarCompiler(CompilerOptions.defaults().withGoldCompatibility(true))
                .compile(text, "calc.grm").language();
        assertTrue(java.util.Arrays.equals(original, CgtWriter.toBytes(language)),
                "calc.cgt compiled with --gold differs from the one made by GOLD Parser Builder");
    }

    @Test
    void goldCompatibilityNumbersImplicitTerminalsBeforeDeclaredOnes() {
        String text = grammar("\"Start Symbol\" = <S>", "Alpha = 'q'", "<S> ::= Alpha 'z'");
        List<String> normal = compile(text).language().symbols().stream().map(s -> s.name()).toList();
        List<String> gold = new GrammarCompiler(CompilerOptions.defaults().withGoldCompatibility(true))
                .compile(text, "t.grm").language().symbols().stream().map(s -> s.name()).toList();
        assertEquals(List.of("EOF", "Error", "Whitespace", "Alpha", "z", "<S>"), normal);
        assertEquals(List.of("EOF", "Error", "Whitespace", "z", "Alpha", "<S>"), gold);
    }

    @Test
    void goldCompatibilityOrdersActionsByKind() {
        Language language = new GrammarCompiler(CompilerOptions.defaults().withGoldCompatibility(true))
                .compile(MINI, "t.grm").language();
        for (var state : language.lalrStates()) {
            List<LalrAction> actions = state.actions();
            for (int i = 1; i < actions.size(); i++) {
                int before = actions.get(i - 1).type().ordinal() * 100000 + actions.get(i - 1).symbolId();
                int after = actions.get(i).type().ordinal() * 100000 + actions.get(i).symbolId();
                assertTrue(before <= after, actions.toString());
            }
        }
    }

    // ---- lexer behaviour -------------------------------------------------------------------------

    private static final String KEYWORDS = grammar(
            "\"Start Symbol\" = <S>",
            "Id = {Letter}+",
            "<S> ::= 'while' Id");

    @Test
    void aTerminalThatCannotRepeatBeatsOneThatCan() {
        GoldEngine engine = engine(KEYWORDS);
        assertEquals(List.of("while:while", "Id:abc"), tokens(engine, "while abc"));
        assertEquals(List.of("Id:whilex"), tokens(engine, "whilex"));
        assertEquals(List.of("Id:whil"), tokens(engine, "whil"));
    }

    @Test
    void grammarsAreCaseInsensitiveUnlessToldOtherwise() {
        assertEquals(List.of("while:WHILE"), tokens(engine(KEYWORDS), "WHILE"));

        GoldEngine sensitive = engine(grammar("\"Case Sensitive\" = True", "\"Start Symbol\" = <S>",
                "Id = {Letter}+", "<S> ::= 'while' Id"));
        assertEquals(List.of("Id:WHILE"), tokens(sensitive, "WHILE"));
        assertEquals(List.of("while:while"), tokens(sensitive, "while"));
        assertTrue(sensitive.language().caseSensitive());
    }

    @Test
    void ansiMappingMakesWindows1252AndUnicodeEquivalentByDefault() {
        String euro = grammar("\"Start Symbol\" = <S>", "Euro = {&20AC}", "<S> ::= Euro");
        assertEquals("Euro", engine(euro).lex("\u0080").tokens().get(0).name());
        assertEquals("Euro", engine(euro).lex("\u20AC").tokens().get(0).name());

        String unicode = grammar("\"Character Mapping\" = 'Unicode'", "\"Start Symbol\" = <S>",
                "Euro = {&20AC}", "<S> ::= Euro");
        assertTrue(engine(unicode).lex("\u0080").hasErrors());
        assertFalse(engine(unicode).lex("\u20AC").hasErrors());
    }

    @Test
    void setsCanBeCombinedAndSubtracted() {
        GoldEngine engine = engine(grammar(
                "\"Case Sensitive\" = True",
                "\"Start Symbol\" = <S>",
                "{Vowel} = [aeiou]",
                "{Consonant} = {Letter} - {Vowel}",
                "C = {Consonant}",
                "V = {Vowel}",
                "<S> ::= C V"));
        assertEquals(List.of("C:b", "V:a"), tokens(engine, "ba"));
        assertEquals(List.of("C:z"), tokens(engine, "z"));
    }

    @Test
    void setsAcceptCharacterCodesAndRanges() {
        GoldEngine engine = engine(grammar(
                "\"Start Symbol\" = <S>",
                "{Hex} = {&30..&39} + {&41..&46}",
                "{Dec} = {#97..#99}",
                "H = {Hex}+",
                "D = {Dec}",
                "<S> ::= H D"));
        // The default case-insensitivity makes the lowercase hex letters match too.
        assertEquals(List.of("H:1aF", "D:b"), tokens(engine, "1aF b"));
        assertEquals(List.of("D:a"), tokens(engine, "a").subList(0, 1));
    }

    @Test
    void regularExpressionsSupportGroupsAlternativesAndRepeats() {
        GoldEngine engine = engine(grammar(
                "\"Start Symbol\" = <S>",
                "Num = {Digit}+ ('.' {Digit}+)? (('e' | 'E') ['+-']? {Digit}+)?",
                "<S> ::= Num"));
        assertEquals(List.of("Num:12"), tokens(engine, "12"));
        assertEquals(List.of("Num:12.5"), tokens(engine, "12.5"));
        assertEquals(List.of("Num:1.5e+10"), tokens(engine, "1.5e+10"));
        assertEquals(List.of("Num:3E7"), tokens(engine, "3E7"));
    }

    @Test
    void theLexerBacktracksToTheLongestCompleteMatch() {
        GoldEngine engine = engine(grammar(
                "\"Start Symbol\" = <S>",
                "Num = {Digit}+ ('.' {Digit}+)?",
                "<S> ::= Num"));
        // "12." is "12" followed by a stray ".", not a number.
        var lexed = engine.lex("12.");
        assertEquals("Num", lexed.tokens().get(0).name());
        assertEquals("12", lexed.tokens().get(0).toString());
        assertTrue(lexed.hasErrors());
    }

    @Test
    void setLiteralsSupportQuotedCharacters() {
        GoldEngine engine = engine(grammar(
                "\"Start Symbol\" = <S>",
                "Punct = ['['']'$|]+",
                "<S> ::= Punct"));
        assertEquals(List.of("Punct:[]$|"), tokens(engine, "[]$|"));
    }

    @Test
    void aLoneQuoteAndLiteralsWithSpacesAreTerminals() {
        GoldEngine engine = engine(grammar("\"Start Symbol\" = <S>", "<S> ::= '' 'two words'"));
        assertEquals(List.of("':'", "two words:two words"), tokens(engine, "' two words"));
    }

    @Test
    void commentsAndWhitespaceTerminalsAreHonoured() {
        GoldEngine engine = engine(grammar(
                "\"Start Symbol\" = <S>",
                "Whitespace = {Whitespace}+",
                "Comment Line = '//'",
                "Comment Start = '/*'",
                "Comment End = '*/'",
                "Id = {Letter}+",
                "<S> ::= Id Id"));
        assertEquals("<S>", engine.parse("a /* skipped */ b // trailing\n").root().name());
        assertEquals("<S>", engine.parse("a // ignore\n b").root().name());
    }

    @Test
    void aTerminalMayBeDefinedAfterItIsFirstUsed() {
        GoldEngine engine = engine(grammar("\"Start Symbol\" = <S>", "<S> ::= Id", "Id = {Letter}+"));
        assertEquals("<S>", engine.parse("abc").root().name());
    }

    @Test
    void emptyRulesAndAlternativesWork() {
        GoldEngine engine = engine(grammar(
                "\"Start Symbol\" = <S>",
                "Id = {Letter}+",
                "<S> ::= <Opt> Id <Opt>",
                "<Opt> ::= ',' | "));
        assertEquals("a", engine.parse("a").root().toString());
        assertEquals(",a,", engine.parse(", a ,").root().toString());
    }

    @Test
    void greatlyOverlappingCharacterSetsAreCompiledQuickly() {
        GoldEngine engine = engine(grammar(
                "\"Start Symbol\" = <S>",
                "{StrChar} = {All Valid} - [\"]",
                "Str = '\"' {StrChar}* '\"'",
                "Other = {All Valid}",
                "<S> ::= Str"));
        assertEquals(List.of("Str:\"hello \u00e9\u4e2d\""), tokens(engine, "\"hello \u00e9\u4e2d\""));
    }

    @Test
    void veryLongLiteralsDoNotOverflowTheStack() {
        String literal = "a".repeat(20000);
        GoldEngine engine = engine(grammar("\"Start Symbol\" = <S>", "<S> ::= '" + literal + "'"));
        assertEquals("<S>", engine.parse(literal).root().name());
    }

    // ---- parser behaviour ------------------------------------------------------------------------

    private static final String DANGLING_ELSE = grammar(
            "\"Start Symbol\" = <Stmt>",
            "Id = {Letter}+",
            "<Stmt> ::= 'if' Id <Stmt> | 'if' Id <Stmt> 'else' <Stmt> | Id");

    @Test
    void shiftReduceConflictsWarnAndPreferTheShift() {
        CompilationResult result = compile(DANGLING_ELSE);
        List<String> warnings = result.diagnostics().all().stream().map(Diagnostic::message).toList();
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).startsWith("Shift-Reduce conflict, assuming shift:"), warnings.get(0));
        assertTrue(warnings.get(0).contains("Either shift: else"), warnings.get(0));

        // "else" binds to the nearest "if".
        Token root = GoldEngine.of(result.language()).parse("if a if b c else d").root();
        assertEquals(3, root.length(), "outer if has no else");
        assertEquals(5, root.child(2).length(), "inner if owns the else");
    }

    @Test
    void shiftReduceConflictsComeWithAnExampleAndBothReadings() {
        String warning = warningsOf(DANGLING_ELSE).get(0);
        assertTrue(warning.contains("Example input that triggers it:\n    if Id if Id Id \u2022 else"), warning);
        assertTrue(warning.contains("Shift (the parser does this):\n    if Id [<Stmt> if Id Id \u2022 else Id]"), warning);
        assertTrue(warning.contains("Reduce (ignored):\n    [<Stmt> if Id [<Stmt> if Id Id] \u2022 else Id]"), warning);

        String expression = warningsOf(grammar(
                "\"Start Symbol\" = <E>",
                "Num = {Digit}+",
                "<E> ::= <E> '+' <E> | Num")).get(0);
        assertTrue(expression.contains("Num + Num \u2022 +"), expression);
        assertTrue(expression.contains("Num + [<E> Num \u2022 + Num]"), expression);
        assertTrue(expression.contains("[<E> [<E> Num + Num] \u2022 + Num]"), expression);
    }

    @Test
    void reduceReduceConflictsShowEachReadingAndMergedStatesGetTheirOwnInputs() {
        String plain = warningsOf(grammar(
                "\"Start Symbol\" = <S>",
                "<S> ::= <A> | <B>",
                "<A> ::= 'x'",
                "<B> ::= 'x'")).get(0);
        assertTrue(plain.contains("Example input that triggers it:\n    x \u2022 (end of input)"), plain);
        assertTrue(plain.contains("Reduce by <A> ::= x:\n    [<S> [<A> x]] \u2022"), plain);
        assertTrue(plain.contains("Reduce by <B> ::= x:\n    [<S> [<B> x]] \u2022"), plain);

        // not LR(1)-free after LALR merges the two states after "e": c and d are each valid for only one context
        String merged = warningsOf(grammar(
                "\"Start Symbol\" = <S>",
                "<S> ::= 'a' <E> 'c' | 'a' <F> 'd' | 'b' <F> 'c' | 'b' <E> 'd'",
                "<E> ::= 'e'",
                "<F> ::= 'e'")).get(0);
        assertTrue(merged.contains("Reduce by <E> ::= e, for the input a e \u2022 c:\n    [<S> a [<E> e] \u2022 c]"), merged);
        assertTrue(merged.contains("Reduce by <F> ::= e, for the input b e \u2022 c:\n    [<S> b [<F> e] \u2022 c]"), merged);
    }

    @Test
    void theReportExplainsConflictsWithTheSameExamples() {
        CompilerOptions options = CompilerOptions.defaults().withReport(true);
        String report = new GrammarCompiler(options).compile(DANGLING_ELSE, "t.grm").report().orElseThrow();
        assertTrue(report.contains("if Id [<Stmt> if Id Id \u2022 else Id]"), report);
    }

    @Test
    void reduceReduceConflictsAreReported() {
        List<String> warnings = warningsOf(grammar(
                "\"Start Symbol\" = <S>",
                "<S> ::= <A> | <B>",
                "<A> ::= 'x'",
                "<B> ::= 'x'"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).startsWith("Reduce-Reduce conflict:"), warnings.get(0));
        assertTrue(warnings.get(0).contains("<A> ::= x") && warnings.get(0).contains("<B> ::= x"));
    }

    @Test
    void lookaheadsThroughNullableChainsAreComplete() {
        // <A> -> <B> -> <C> -> (empty); "end" must be a valid lookahead for reducing the empty <C>.
        GoldEngine engine = engine(grammar(
                "\"Start Symbol\" = <S>",
                "<S> ::= <A> 'end'",
                "<A> ::= <B>",
                "<B> ::= <C>",
                "<C> ::= "));
        assertEquals("<S>", engine.parse("end").root().name());
    }

    @Test
    void leftAndRightRecursionBothWork() {
        GoldEngine engine = engine(grammar(
                "\"Start Symbol\" = <S>",
                "Id = {Letter}+",
                "<S> ::= <L> ';' <R>",
                "<L> ::= <L> Id | Id",
                "<R> ::= Id <R> | Id"));
        assertEquals("<S>", engine.parse("a b c ; d e f").root().name());
    }

    // ---- errors and warnings ---------------------------------------------------------------------

    @Test
    void aMissingStartSymbolIsAnError() {
        assertTrue(errorOf(grammar("<S> ::= 'x'")).contains("No start symbol specified"));
    }

    @Test
    void anUnknownStartSymbolIsAnError() {
        assertTrue(errorOf(grammar("\"Start Symbol\" = <Nope>", "<S> ::= 'x'"))
                .contains("Invalid start symbol: 'Nope'"));
    }

    @Test
    void usingAnUndefinedNonTerminalIsAnErrorWithItsLocation() {
        String message = errorOf(grammar("\"Start Symbol\" = <S>", "<S> ::= 'x' <Missing>"));
        assertTrue(message.contains("t.grm(2:"), message);
        assertTrue(message.contains("Nonterminal '<Missing>' is used in a rule but is never defined"), message);
    }

    @Test
    void usingAnUndefinedSetIsAnError() {
        String message = errorOf(grammar("\"Start Symbol\" = <S>", "T = {Nope}+", "<S> ::= T"));
        assertTrue(message.contains("Character set is not defined: 'Nope'"), message);
    }

    @Test
    void invalidCharacterCodesAreErrors() {
        assertTrue(errorOf(grammar("\"Start Symbol\" = <S>", "{X} = {&ZZ}", "<S> ::= 'a'"))
                .contains("Invalid character constant: '&ZZ'"));
        assertTrue(errorOf(grammar("\"Start Symbol\" = <S>", "{X} = {#1..#x}", "<S> ::= 'a'"))
                .contains("Invalid character range: '#1..#x'"));
        assertTrue(errorOf(grammar("\"Start Symbol\" = <S>", "{X} = {#70000}", "<S> ::= 'a'"))
                .contains("Invalid character constant"));
    }

    @Test
    void invalidParameterValuesAreErrors() {
        String caseMessage = errorOf(grammar("\"Case Sensitive\" = maybe", "\"Start Symbol\" = <S>", "<S> ::= 'x'"));
        assertTrue(caseMessage.contains("Must be true or false"), caseMessage);
        String mappingMessage = errorOf(grammar("\"Character Mapping\" = 'EBCDIC'", "\"Start Symbol\" = <S>", "<S> ::= 'x'"));
        assertTrue(mappingMessage.contains("Must be Unicode, Windows-1252, or ANSI"), mappingMessage);
    }

    @Test
    void whitespaceAndCommentTerminalsCannotBeUsedInRules() {
        String message = errorOf(grammar("\"Start Symbol\" = <S>", "Comment Line = '//'", "<S> ::= 'x' Whitespace"));
        assertTrue(message.contains("Whitespace and comment symbols are not allowed in rules"), message);
    }

    @Test
    void zeroLengthTerminalsAreErrors() {
        String message = errorOf(grammar("\"Start Symbol\" = <S>", "Z = {Digit}*", "<S> ::= Z"));
        assertTrue(message.contains("Terminal 'Z' can be zero-length"), message);
    }

    @Test
    void terminalsThatMatchTheSameTextAreAmbiguous() {
        String message = errorOf(grammar("\"Start Symbol\" = <S>", "A = {Letter}+", "B = {Letter}+", "<S> ::= A B"));
        assertTrue(message.contains("Ambiguous terminals: 'A' 'B'"), message);
    }

    @Test
    void syntaxErrorsInTheGrammarAreReported() {
        GrammarCompileException e = assertThrows(GrammarCompileException.class,
                () -> compile("\"Name\" = \n<S> ::= 'x'\n"));
        assertTrue(e.getMessage().contains("t.grm(") && e.getMessage().contains("Unexpected"), e.getMessage());
        assertThrows(GrammarCompileException.class, () -> compile("\"Name\" = 'x' $$$\n"));
    }

    @Test
    void duplicateDefinitionsOnlyWarn() {
        List<String> warnings = warningsOf(grammar(
                "\"Start Symbol\" = <S>", "T = 'a'", "T = 'b'", "<S> ::= T"));
        assertEquals(List.of("Duplicate definition for the terminal 'T'"), warnings);

        warnings = warningsOf(grammar("\"Start Symbol\" = <S>", "{X} = [a]", "{x} = [b]", "<S> ::= 'k'"));
        assertEquals(List.of("Set redefined: '{x}'"), warnings);

        warnings = warningsOf(grammar("\"Start Symbol\" = <S>", "{Letter} = [a]", "<S> ::= 'k'"));
        assertEquals(List.of("Set redefined: '{Letter}'"), warnings);
    }

    @Test
    void redefiningARuleAddsToItWithAWarning() {
        CompilationResult result = compile(grammar("\"Start Symbol\" = <S>", "<S> ::= 'a'", "<S> ::= 'b'"));
        assertEquals(List.of("Rule was already defined for '<S>'"),
                result.diagnostics().all().stream().map(Diagnostic::message).toList());
        GoldEngine engine = GoldEngine.of(result.language());
        assertEquals("<S>", engine.parse("a").root().name());
        assertEquals("<S>", engine.parse("b").root().name());
    }

    @Test
    void unknownParametersAndAwkwardNamesWarn() {
        assertEquals(List.of("Unrecognized parameter: 'Flavour'"),
                warningsOf(grammar("\"Flavour\" = 'x'", "\"Start Symbol\" = <S>", "<S> ::= 'a'")));

        List<String> warnings = warningsOf(grammar("\"Start Symbol\" = <S>", "<S> ::= ' a' 'b  c'"));
        assertEquals(2, warnings.size());
        assertTrue(warnings.get(0).contains("leading/trailing whitespace"));
        assertTrue(warnings.get(1).contains("consecutive spaces"));
    }

    @Test
    void diagnosticsKnowTheirSourceLocation() {
        CompilationResult result = compile(grammar("\"Flavour\" = 'x'", "\"Start Symbol\" = <S>", "<S> ::= 'a'"));
        Diagnostic warning = result.diagnostics().all().get(0);
        assertEquals(1, warning.location().line());
        assertTrue(warning.toString().startsWith("t.grm(1:1): Warning: Unrecognized parameter"), warning.toString());
        assertEquals("0 Error(s), 1 Warning(s)", result.diagnostics().summary().lines().reduce((a, b) -> b).orElse(""));
    }

    @Test
    void errorsAreCollectedTogether() {
        GrammarCompileException e = assertThrows(GrammarCompileException.class, () -> compile(grammar(
                "\"Start Symbol\" = <S>", "Z = {Digit}*", "A = {Nope}", "<S> ::= Z A")));
        assertTrue(e.diagnostics().size() >= 2, e.diagnostics().toString());
        assertTrue(e.getMessage().contains("Error(s)"));
    }

    // ---- options -------------------------------------------------------------------------------

    @Test
    void debugInfoIsOnlyProducedOnRequest() {
        assertTrue(compile(MINI).debug().isEmpty());
        var debug = new GrammarCompiler(CompilerOptions.defaults().withDebugInfo(true))
                .compile(MINI, "t.grm").debug().orElseThrow();
        assertTrue(debug.nfaDot().startsWith("digraph fsm {"));
        assertTrue(debug.dfaDot().contains("S_0"));
        assertTrue(debug.nfaDot().contains("style=dashed color=red"), "epsilon edges are drawn");
    }

    @Test
    void progressIsReportedStepByStep() {
        List<String> lines = new ArrayList<>();
        new GrammarCompiler(CompilerOptions.defaults().withProgress(lines::add)).compile(MINI, "t.grm");
        assertEquals(7, lines.size(), lines.toString());
        assertTrue(lines.get(0).startsWith("Parsing grammar description...done ("));
    }

    @Test
    void reportsTheNfaSize() {
        assertTrue(compile(MINI).nfaStateCount() > 10);
    }

    // ---- equivalence with GOLD-produced tables ------------------------------------------------------

    private static Language goldReference(String name) {
        return new CgtLanguageLoader().load(TestLanguages.lang(name + ".cgt"));
    }

    private static Language compileBundled(String name, boolean gold) {
        String text = SourceReader.readFile(TestLanguages.lang(name + ".grm"));
        return new GrammarCompiler(CompilerOptions.defaults().withGoldCompatibility(gold))
                .compile(text, name + ".grm").language();
    }

    @Test
    void compiledTablesBehaveExactlyLikeGoldsForTheBundledGrammars() {
        for (String name : List.of("calc", "grm", "grmp", "dlex")) {
            for (boolean gold : new boolean[] {false, true}) {
                var difference = LanguageEquivalence.difference(compileBundled(name, gold), goldReference(name));
                assertFalse(difference.isPresent(), name + " gold=" + gold + ": " + difference.orElse(""));
            }
        }
    }

    @Test
    void tablesHaveTheSameShapeAsGoldsForTheBundledGrammars() {
        for (String name : List.of("calc", "grm", "grmp", "tmpl", "dlex")) {
            Language mine = compileBundled(name, false);
            Language reference = goldReference(name);
            assertEquals(reference.symbols().size(), mine.symbols().size(), name + " symbols");
            assertEquals(reference.rules().size(), mine.rules().size(), name + " rules");
            assertEquals(reference.lalrStates().size(), mine.lalrStates().size(), name + " LALR states");
        }
    }

    @Test
    void theEquivalenceCheckerNoticesRealDifferences() {
        Language calc = goldReference("calc");
        assertFalse(LanguageEquivalence.difference(calc, calc).isPresent());

        Language other = compile(grammar("\"Start Symbol\" = <Add Exp>", "Number = {Digit}+",
                "<Add Exp> ::= <Add Exp> '+' Number | Number")).language();
        assertTrue(LanguageEquivalence.difference(calc, other).isPresent());

        // Same symbols and parser, but one DFA state no longer accepts.
        List<DfaState> states = new ArrayList<>(calc.dfaStates());
        int accepting = 0;
        while (!states.get(accepting).accept()) {
            accepting++;
        }
        states.set(accepting, new DfaState(false, -1, states.get(accepting).edges()));
        Language tweaked = calc.toBuilder().dfaStates(states).build();
        assertTrue(LanguageEquivalence.difference(calc, tweaked).isPresent());
    }

    /** The shape of a parse tree: rule text for non-terminals, content for terminals. */
    private static String shape(Language language, Token token) {
        if (token.children().isEmpty() && token.type() != SymbolType.NON_TERMINAL) {
            return token.name() + "'" + token.toString() + "'";
        }
        StringBuilder sb = new StringBuilder("(").append(language.ruleToString(token.ruleId()));
        token.children().forEach(child -> sb.append(' ').append(shape(language, child)));
        return sb.append(')').toString();
    }

    @Test
    void parsingWithACompiledLanguageGivesTheSameTreesAsGolds() throws Exception {
        for (String sample : List.of("valid_sample1.calc", "valid_sample2.calc", "valid_sample3.calc")) {
            String source = SourceReader.readFile(TestLanguages.lang(sample));
            Language mine = compileBundled("calc", false);
            Language reference = goldReference("calc");
            assertEquals(shape(reference, GoldEngine.of(reference).parse(source).root()),
                    shape(mine, GoldEngine.of(mine).parse(source).root()), sample);
        }
        for (String bad : List.of("invalid_sample1.calc", "invalid_sample2.calc", "invalid_sample3.calc")) {
            String source = SourceReader.readFile(TestLanguages.lang(bad));
            Language mine = compileBundled("calc", false);
            GoldEngine reference = GoldEngine.fromCgt(TestLanguages.lang("calc.cgt"));
            ParseException expected = assertThrows(ParseException.class, () -> reference.parse(source, bad));
            ParseException actual = assertThrows(ParseException.class, () -> GoldEngine.of(mine).parse(source, bad));
            assertEquals(expected.getClass(), actual.getClass(), bad);
            assertEquals(expected.getMessage(), actual.getMessage(), bad);
        }
    }

    @Test
    void theCompilerCanCompileItsOwnGrammarLanguage() {
        // grm.grm describes the language that grm.cgt parses; a compiler built from it must parse every
        // bundled grammar file to exactly the same trees as the original.
        Language mine = compileBundled("grm", false);
        Language reference = goldReference("grm");
        for (String file : List.of("calc", "grm", "grmp", "tmpl", "dlex", "test-conflicts")) {
            String source = SourceReader.readFile(TestLanguages.lang(file + ".grm"));
            assertEquals(shape(reference, GoldEngine.of(reference).parse(source).root()),
                    shape(mine, GoldEngine.of(mine).parse(source).root()), file + ".grm");
        }
    }

    @Test
    void aCompiledDLexerTokenizesLikeTheOriginal() {
        String source = String.join("\n",
                "module foo.bar;",
                "/* block */ // line",
                "/+ nested /+ inner +/ +/",
                "int main(string[] args) {",
                "  auto x = 0x1F + 3.14e-2 * 'c' - \"str\\n\" ~ `raw`;",
                "  return x >>>= 2 ? a.b : c!(d);",
                "}");
        Language mine = compileBundled("dlex", false);
        Language reference = goldReference("dlex");
        var expected = GoldEngine.of(reference).lex(source);
        var actual = GoldEngine.of(mine).lex(source);
        assertFalse(expected.hasErrors());
        assertEquals(describe(expected.tokens()), describe(actual.tokens()));
        assertNotNull(actual.tokens());
    }

    private static List<String> describe(List<Token> tokens) {
        return tokens.stream().map(t -> t.name() + "|" + t.toString(TokenToStringMode.FULL)
                + "|" + t.line() + ":" + t.column()).toList();
    }

    @Test
    void lexErrorsInCompiledLanguagesMatchGolds() {
        Language mine = compileBundled("calc", false);
        LexException expected = assertThrows(LexException.class,
                () -> GoldEngine.fromCgt(TestLanguages.lang("calc.cgt")).parse("1 + $ ??", "f"));
        LexException actual = assertThrows(LexException.class, () -> GoldEngine.of(mine).parse("1 + $ ??", "f"));
        assertEquals(expected.getMessage(), actual.getMessage());
    }
}
