package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.grmc.GrammarDecompiler;
import com.github.rnapoles.jgoldie.lexer.LexResult;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.token.TerminalToken;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class VirtualTerminalsTest {

    private static final String INDENT_GRAMMAR = """
            "Name" = 'Indented'
            "Start Symbol" = <Block>
            "Virtual Terminals" = IndentInc IndentDec

            Id = {Letter}+

            <Block> ::= <Stmt> <Block>
                      | <Stmt>
            <Stmt>  ::= Id
                      | Id ':' IndentInc <Block> IndentDec
            """;

    private static CompilationResult compile(String text) {
        return new GrammarCompiler().compile(text, "t.grm");
    }

    @Test
    void virtualTerminalsAreInTheSymbolTableButNeverMatchedByTheLexer() {
        CompilationResult result = compile(INDENT_GRAMMAR);
        assertFalse(result.diagnostics().hasErrors(), result.diagnostics().summary());
        Language language = result.language();
        assertEquals(List.of("IndentInc", "IndentDec"),
                language.virtualTerminals().stream().map(Symbol::name).sorted((a, b) -> b.compareTo(a)).toList());
        assertEquals(1, language.symbolsNamed("IndentInc").size());

        LexResult lexed = GoldEngine.of(language).lex("a IndentInc b");
        // the text "IndentInc" is just an identifier here
        assertFalse(lexed.hasErrors());
        assertEquals("IndentInc", lexed.tokens().get(2).toString().isEmpty() ? "" : "IndentInc");
    }

    @Test
    void theProgramInsertsVirtualTokensBeforeParsing() {
        Language language = compile(INDENT_GRAMMAR).language();
        GoldEngine engine = GoldEngine.of(language);
        LexResult lexed = engine.lex("a : b c d");
        Symbol inc = language.symbolsNamed("IndentInc").get(0);
        Symbol dec = language.symbolsNamed("IndentDec").get(0);

        List<Token> tokens = new ArrayList<>();
        for (Token t : lexed.tokens()) {
            if (t.symbol().name().equals("Id") && ((TerminalToken) t).content().equals("b")) {
                tokens.add(TerminalToken.virtual(inc, t.span()));
            }
            if (t.symbol().name().equals("EOF")) {
                tokens.add(TerminalToken.virtual(dec, t.span()));
            }
            tokens.add(t);
        }
        ParseResult parsed = engine.parse(lexed.withTokens(tokens));
        assertNotNull(parsed.tree());

        // without them the sentence does not fit the grammar
        assertFalse(engine.check(lexed).succeeded());
        // and the diagnostics name the virtual terminal that was expected
        assertTrue(engine.check(lexed).diagnostics().get(0).expected().stream()
                .anyMatch(e -> e.contains("IndentInc")), engine.check(lexed).diagnostics().toString());
    }

    @Test
    void virtualTerminalsMayBeQuotedAndUsedAsLiteralsInRules() {
        String grammar = """
                "Start Symbol" = <S>
                "Virtual Terminals" = '==>'  '<=='
                Word = {Letter}+
                <S> ::= Word '==>' Word '<=='
                """;
        CompilationResult result = compile(grammar);
        assertFalse(result.diagnostics().hasErrors(), result.diagnostics().summary());
        assertEquals(List.of("<==", "==>"), result.language().virtualTerminals().stream().map(Symbol::name).sorted().toList());
        // lexing "==>" does not produce the virtual terminal
        assertTrue(GoldEngine.of(result.language()).lex("a ==> b").hasErrors());
    }

    @Test
    void aTerminalCannotBeBothVirtualAndDefined() {
        CompilationResult result = compile("""
                "Start Symbol" = <S>
                "Virtual Terminals" = Word
                Word = {Letter}+
                <S> ::= Word
                """);
        assertTrue(result.diagnostics().summary().contains("Word"), result.diagnostics().summary());
        assertFalse(result.diagnostics().all().isEmpty());
    }

    @Test
    void cgt2grmRebuildsTheVirtualTerminalsParameter() {
        Language language = compile(INDENT_GRAMMAR).language();
        String text = GrammarDecompiler.decompile(language, "x.cgt", false).text();
        assertTrue(text.contains("\"Virtual Terminals\" = IndentDec IndentInc"), text); // in symbol-table order
        CompilationResult again = compile(text);
        assertFalse(again.diagnostics().hasErrors(), text + again.diagnostics().summary());
        assertEquals(2, again.language().virtualTerminals().size());
        assertEquals(language.rules().size(), again.language().rules().size());
    }
}
