package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.grmc.GrammarDecompiler;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GrammarDecompilerTest {

    private static Language load(String file) {
        return new CgtLanguageLoader().load(Path.of(file));
    }

    private static Language rebuild(Language original) {
        GrammarDecompiler.Result result = GrammarDecompiler.decompile(original, "x.cgt", true);
        assertTrue(result.warnings().isEmpty(), result.warnings().toString());
        CompilationResult compiled = new GrammarCompiler().compile(result.text(), "rebuilt.grm");
        assertFalse(compiled.diagnostics().hasErrors(), result.text() + "\n" + compiled.diagnostics().summary());
        return compiled.language();
    }

    private static List<String> ruleTexts(Language l) {
        List<String> texts = new ArrayList<>();
        for (Rule r : l.rules()) {
            StringBuilder sb = new StringBuilder(l.symbol(r.symbolIndex()).name()).append(" ::=");
            r.subSymbolIndices().forEach(s -> sb.append(' ').append(l.symbol(s).name()));
            texts.add(sb.toString());
        }
        return texts;
    }

    /** Both lexers give the same symbol (by name) for every text: compared on the product automaton. */
    private static void assertSameLexer(Language a, Language b) {
        TreeSet<Integer> breaks = new TreeSet<>();
        for (Language l : List.of(a, b)) {
            l.charSets().forEach(cs -> cs.ranges().forEach(r -> {
                breaks.add(r.start());
                breaks.add(r.end() + 1);
            }));
        }
        List<Integer> chars = new ArrayList<>();
        for (int bp : breaks) {
            // (a case-insensitive lexer treats the two cases of a letter alike; grmc closes a set such as the
            // Latin-1 micro sign only in one direction, so non-ASCII letters are left out of the comparison)
            boolean letterCase = !a.caseSensitive() && (Character.isUpperCase(bp) || (bp >= 0x80 && Character.isLowerCase(bp)));
            if (bp <= 0xFFFF && !letterCase) {
                chars.add(bp);
            }
        }
        Set<Long> seen = new HashSet<>();
        Deque<int[]> todo = new ArrayDeque<>();
        todo.add(new int[] {a.initialDfaState(), b.initialDfaState()});
        seen.add(((long) a.initialDfaState() << 32) | b.initialDfaState());
        while (!todo.isEmpty()) {
            int[] pair = todo.pop();
            var sa = a.dfaState(pair[0]);
            var sb = b.dfaState(pair[1]);
            assertEquals(sa.accept(), sb.accept(), "accepting differs");
            if (sa.accept()) {
                assertEquals(a.symbol(sa.acceptSymbolIndex()).name(), b.symbol(sb.acceptSymbolIndex()).name());
            }
            for (int c : chars) {
                int ta = target(a, sa.edges(), c);
                int tb = target(b, sb.edges(), c);
                assertEquals(ta < 0, tb < 0, "a character is accepted by one lexer only: " + c);
                if (ta >= 0 && seen.add(((long) ta << 32) | tb)) {
                    todo.add(new int[] {ta, tb});
                }
            }
        }
    }

    private static int target(Language l, List<DfaEdge> edges, int c) {
        for (DfaEdge e : edges) {
            if (l.charSet(e.charSetIndex()).matches(c)) {
                return e.targetStateIndex();
            }
        }
        return -1;
    }

    @ParameterizedTest
    @ValueSource(strings = {"Simple", "calc", "commas-values", "commas", "dlex", "grm", "grmp", "list", "tmpl"})
    void theRebuiltGrammarCompilesToTheSameLanguage(String name) {
        Language original = load("lang/" + name + ".cgt");
        Language rebuilt = rebuild(original);
        assertEquals(new TreeSet<>(ruleTexts(original)), new TreeSet<>(ruleTexts(rebuilt)));
        assertEquals(original.rules().size(), rebuilt.rules().size());
        assertEquals(original.name(), rebuilt.name());
        assertEquals(original.caseSensitive(), rebuilt.caseSensitive());
        assertEquals(original.startSymbol().name(), rebuilt.startSymbol().name());
        assertSameLexer(original, rebuilt);
    }

    @Test
    void theRebuiltGoldCalcGrammarReadsLikeTheOriginal() {
        String text = GrammarDecompiler.decompile(load("lang/calc.cgt"), "calc.cgt", false).text();
        assertTrue(text.contains("Number = {Digit}+"), text);
        assertTrue(text.contains("<Add Exp> ::= <Add Exp> '+' <Mult Exp>"), text);
        assertTrue(text.contains("\"Start Symbol\" = <Add Exp>"), text);
        assertFalse(text.contains("!"), text);
    }

    @Test
    void keywordsAreNotFoldedIntoTheIdentifierPattern() {
        String text = GrammarDecompiler.decompile(load("lang/Simple.cgt"), "Simple.cgt", false).text();
        assertTrue(text.contains("Id = {Letter} {Alphanumeric}*"), text);
    }

    private static Language compileText(String text) {
        CompilationResult r = new GrammarCompiler().compile(text, "t.grm");
        assertFalse(r.diagnostics().hasErrors(), r.diagnostics().summary());
        return r.language();
    }

    @Test
    void setsAreNamedAfterTheirContents() {
        Language original = compileText("""
                "Start Symbol" = <S>
                "Case Sensitive" = True
                {Hex Digit} = {Digit} + [ABCDEFabcdef]
                {Id Start}  = {Letter} + [_]
                {Text Ch}   = {Printable} - ["]
                Hex  = '0x' {Hex Digit}+
                Id   = {Id Start} {Alphanumeric}*
                Text = '"' {Text Ch}* '"'
                <S> ::= Hex | Id | Text
                """);
        String text = GrammarDecompiler.decompile(original, "x.cgt", false).text();
        assertTrue(text.contains("{Hex Digit} = {Digit} + [ABCDEFabcdef]"), text);
        assertTrue(text.contains("{Letter Plus Underscore} = {Letter} + [_]"), text);
        assertTrue(text.contains("{Printable Minus Quote} = {Printable} - [\"]"), text);
        assertTrue(text.contains("Hex = '0x' {Hex Digit}+"), text);
        assertFalse(text.contains("Chars}"), text);
        assertSameLexer(original, rebuild(original));
    }

    @Test
    void sharedBeginningsAndEndsOfAlternativesAreMerged() {
        Language original = compileText("""
                "Start Symbol" = <S>
                Op = '<' | '<=' | '<<' | '<<=' | '<>'
                Num = {Digit}+ '.' {Digit}+ | {Digit}+
                <S> ::= Op | Num
                """);
        String text = GrammarDecompiler.decompile(original, "x.cgt", false).text();
        String op = text.lines().filter(l -> l.startsWith("Op =")).findFirst().orElseThrow();
        assertEquals("Op = '<' ([=>] | '<' '='?)?", op);
        assertTrue(text.contains("Num = {Digit}+ ('.' {Digit}+)?"), text);
        assertSameLexer(original, rebuild(original));
    }

    @Test
    void longAlternationsContinueOnLinesStartingWithABar() {
        StringBuilder grammar = new StringBuilder("\"Start Symbol\" = <S>\nWord =");
        String[] words = {"quartz", "bishop", "marmot", "violet", "jigsaw", "fabric", "zephyr", "cobalt", "tundra",
                "dagger", "lumber", "nectar", "oyster", "pewter", "ripple", "saddle", "walnut", "yonder", "humble"};
        for (int i = 0; i < words.length; i++) {
            grammar.append(i == 0 ? " '" : " | '").append(words[i]).append('\'');
        }
        grammar.append("\n<S> ::= Word\n");
        Language original = compileText(grammar.toString());
        String text = GrammarDecompiler.decompile(original, "x.cgt", false).text();
        assertTrue(text.contains("\n     | "), text);
        assertTrue(text.lines().allMatch(l -> l.length() <= 110), text);
        assertSameLexer(original, rebuild(original));
    }
}
