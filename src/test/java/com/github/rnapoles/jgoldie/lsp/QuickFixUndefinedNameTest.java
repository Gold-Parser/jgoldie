package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class QuickFixUndefinedNameTest {

    private static List<Map<String, Object>> actions(String text) {
        List<Map<String, Object>> diagnostics = new DiagnosticsProvider().diagnose(text, "t.grm");
        return new CodeActionProvider().actions(GrammarDocument.of(text), LspFixtures.URI, diagnostics);
    }

    private static Map<String, Object> titled(List<Map<String, Object>> actions, String title) {
        return actions.stream().filter(a -> title.equals(a.get("title"))).findFirst().orElseThrow(
                () -> new AssertionError(title + " not in " + actions.stream().map(a -> a.get("title")).toList()));
    }

    private static final String MISSPELT = "\"Start Symbol\" = <Expr>\n<Expr> ::= <Exp> | 'x'\n";

    @Test
    void offersAClosestSpelledNonterminal() {
        assertEquals("\"Start Symbol\" = <Expr>\n<Expr> ::= <Expr> | 'x'\n",
                LspEdits.apply(MISSPELT, LspEdits.editsOf(titled(actions(MISSPELT), "Change to '<Expr>'"))));
    }

    @Test
    void offersToCreateTheMissingRuleAtTheEndOfTheFile() {
        assertEquals(MISSPELT + "\n<Exp> ::= \n",
                LspEdits.apply(MISSPELT, LspEdits.editsOf(titled(actions(MISSPELT), "Create rule for '<Exp>'"))));
    }

    @Test
    void changeRenamesEveryUseOfTheUndefinedName() {
        String text = "\"Start Symbol\" = <Expr>\n<Expr> ::= <Exp> | <Exp> 'x'\n";
        List<?> edits = LspEdits.editsOf(titled(actions(text), "Change to '<Expr>'"));
        assertEquals(2, edits.size());
    }

    @Test
    void undefinedSetGetsTheBuiltInSetWithASimilarName() {
        String text = "\"Start Symbol\" = <Expr>\nT = {Lettr}+\n<Expr> ::= T\n";
        assertEquals("\"Start Symbol\" = <Expr>\nT = {Letter}+\n<Expr> ::= T\n",
                LspEdits.apply(text, LspEdits.editsOf(titled(actions(text), "Change to '{Letter}'"))));
    }

    @Test
    void undefinedSetCanBeCreated() {
        String text = "\"Start Symbol\" = <Expr>\nT = {Mine}+\n<Expr> ::= T\n";
        String fixed = LspEdits.apply(text, LspEdits.editsOf(titled(actions(text), "Create set '{Mine}'")));
        assertTrue(fixed.endsWith("\n{Mine} = {Letter}\n"), fixed);
    }

    @Test
    void doesNotOfferNamesThatAreNotCloseToTheUndefinedOne() {
        String text = "\"Start Symbol\" = <Expr>\n<Expr> ::= <Zzzzzz>\n";
        assertTrue(actions(text).stream().noneMatch(a -> String.valueOf(a.get("title")).startsWith("Change to")));
    }
}
