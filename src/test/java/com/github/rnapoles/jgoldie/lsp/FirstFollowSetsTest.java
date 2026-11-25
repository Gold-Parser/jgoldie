package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class FirstFollowSetsTest {

    private final FirstFollowSets sample = new FirstFollowSets(HoverFixtures.compile(LspFixtures.SAMPLE));

    @Test
    void firstOfARecursiveRuleIsTheFirstTerminalOfItsBase() {
        assertEquals(Set.of("Number"), sample.first(sample.indexOf("Expr")));
    }

    @Test
    void followOfTheStartSymbolHasEndOfInputAndWhatFollowsItInRules() {
        assertEquals(Set.of("'+'", "end of input"), sample.follow(sample.indexOf("Expr")));
    }

    @Test
    void followPropagatesToTheLastSymbolOfARule() {
        assertEquals(Set.of("'+'", "end of input"), sample.follow(sample.indexOf("Term")));
    }

    @Test
    void indexOfIgnoresCaseAndReportsUnknownNames() {
        assertTrue(sample.indexOf("expr") >= 0);
        assertEquals(-1, sample.indexOf("Nope"));
    }

    @Test
    void anEmptyRuleMakesAnonterminalNullable() {
        FirstFollowSets sets = new FirstFollowSets(HoverFixtures.compile(
                "\"Start Symbol\" = <S>\n<S> ::= <L> 'b'\n<L> ::= <L> 'a' |\n"));
        int list = sets.indexOf("L");
        assertTrue(sets.isNullable(list));
        assertEquals(Set.of("a"), sets.first(list)); // a literal that looks like a name is shown unquoted
        assertEquals(Set.of("a", "b"), sets.follow(list));
    }

    @Test
    void aNonterminalWithoutEmptyRuleIsNotNullable() {
        assertFalse(sample.isNullable(sample.indexOf("Term")));
    }
}
