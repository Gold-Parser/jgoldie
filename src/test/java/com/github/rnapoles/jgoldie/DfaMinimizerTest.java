package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.token.TokenToStringMode;
import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.cgt.CgtWriter;
import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.CompilerOptions;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.grmc.dfa.DfaMinimizer;
import com.github.rnapoles.jgoldie.grmc.dfa.DfaResult;
import com.github.rnapoles.jgoldie.io.SourceReader;
import com.github.rnapoles.jgoldie.lexer.LexResult;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.LanguageValidator;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class DfaMinimizerTest {

    private static String grammar(String... lines) {
        return String.join("\n", lines) + "\n";
    }

    private static CompilationResult compile(String text, boolean minimize) {
        return new GrammarCompiler(CompilerOptions.defaults().withMinimizedDfa(minimize)).compile(text, "t.grm");
    }

    private static Language language(String text, boolean minimize) {
        return compile(text, minimize).language();
    }

    private static String bundled(String name) {
        return SourceReader.readFile(TestLanguages.lang(name + ".grm"));
    }

    private static final List<String> BUNDLED = List.of("calc", "tmpl", "grm", "grmp", "dlex");

    // ---- what gets merged --------------------------------------------------------------------------

    @Test
    void statesThatBehaveTheSameAreMerged() {
        // After "a" and after "c" the lexer expects "b" and then accepts T; likewise after "ab" and "cb".
        String text = grammar("\"Case Sensitive\" = True", "\"Start Symbol\" = <S>", "T = 'ab' | 'cb'", "<S> ::= T");
        // start, a, c, ab, cb, and the whitespace state
        assertEquals(6, language(text, false).dfaStates().size());
        assertEquals(4, language(text, true).dfaStates().size());
    }

    @Test
    void statesThatAcceptDifferentTerminalsAreKept() {
        String text = grammar("\"Case Sensitive\" = True", "\"Start Symbol\" = <S>", "A = 'xa'", "B = 'xb'", "<S> ::= A B");
        assertEquals(language(text, false).dfaStates().size(), language(text, true).dfaStates().size());
    }

    @Test
    void statesThatDifferInWhatMayFollowAreKept() {
        // After "a" a "b" must follow, after "c" a "d": those two states differ. The accepting ones merge.
        String text = grammar("\"Case Sensitive\" = True", "\"Start Symbol\" = <S>", "T = 'ab' | 'cd'", "<S> ::= T");
        assertEquals(6, language(text, false).dfaStates().size()); // start, a, c, ab, cd, whitespace
        assertEquals(5, language(text, true).dfaStates().size());
    }

    @Test
    void anAlreadyMinimalDfaIsReturnedUnchanged() {
        Language plain = language(bundled("calc"), false);
        Language minimized = language(bundled("calc"), true);
        assertEquals(plain.dfaStates(), minimized.dfaStates());
        assertEquals(plain.charSets(), minimized.charSets());
    }

    @Test
    void theInitialStateStaysFirst() {
        for (String name : BUNDLED) {
            assertEquals(0, language(bundled(name), true).initialDfaState(), name);
        }
    }

    @Test
    void mergingNeverProducesMoreThanItStartedWith() {
        for (String name : BUNDLED) {
            assertTrue(language(bundled(name), true).dfaStates().size() <= language(bundled(name), false).dfaStates().size(), name);
        }
    }

    @Test
    void realGrammarsShrink() {
        assertEquals(11, language(bundled("tmpl"), true).dfaStates().size());
        assertEquals(34, language(bundled("grm"), true).dfaStates().size());
        assertEquals(43, language(bundled("grmp"), true).dfaStates().size());
        assertEquals(686, language(bundled("dlex"), true).dfaStates().size());
    }

    // ---- nothing else changes -----------------------------------------------------------------------

    @Test
    void onlyTheLexerTableChanges() {
        for (String name : BUNDLED) {
            Language plain = language(bundled(name), false);
            Language minimized = language(bundled(name), true);
            assertEquals(plain.symbols(), minimized.symbols(), name);
            assertEquals(plain.rules(), minimized.rules(), name);
            assertEquals(plain.lalrStates(), minimized.lalrStates(), name);
            assertEquals(plain.startSymbolIndex(), minimized.startSymbolIndex(), name);
            assertEquals(plain.initialLalrState(), minimized.initialLalrState(), name);
            assertTrue(LanguageValidator.validate(minimized).isEmpty(), name + ": " + LanguageValidator.validate(minimized));
        }
    }

    @Test
    void theCompilerReportsHowManyStatesItStartedWith() {
        CompilationResult plain = compile(bundled("tmpl"), false);
        CompilationResult minimized = compile(bundled("tmpl"), true);
        assertEquals(13, plain.unminimizedDfaStateCount());
        assertEquals(13, minimized.unminimizedDfaStateCount());
        assertEquals(11, minimized.language().dfaStates().size());
    }

    @Test
    void minimizingIsOffUnlessAskedFor() {
        assertFalse(CompilerOptions.defaults().minimizeDfa());
        assertTrue(CompilerOptions.defaults().withMinimizedDfa(true).minimizeDfa());
        assertEquals(language(bundled("tmpl"), false).dfaStates().size(),
                new GrammarCompiler().compile(bundled("tmpl"), "t.grm").language().dfaStates().size());
    }

    @Test
    void combinesWithGoldCompatibility() {
        Language language = new GrammarCompiler(CompilerOptions.defaults().withGoldCompatibility(true).withMinimizedDfa(true))
                .compile(bundled("grm"), "grm.grm").language();
        assertEquals(34, language.dfaStates().size());
        assertFalse(LanguageEquivalence.difference(language, language(bundled("grm"), false)).isPresent());
    }

    @Test
    void theMinimizedTableSurvivesAWriteAndReload() {
        Language minimized = language(bundled("grm"), true);
        Language reloaded = new CgtLanguageLoader().load(CgtWriter.toBytes(minimized), "m.cgt");
        assertEquals(minimized.dfaStates(), reloaded.dfaStates());
        assertEquals("<Grammar>", GoldEngine.of(reloaded).parse(bundled("calc"), "calc.grm").root().name());
    }

    @Test
    void progressMentionsTheStepOnlyWhenItRuns() {
        List<String> with = new ArrayList<>();
        List<String> without = new ArrayList<>();
        new GrammarCompiler(CompilerOptions.defaults().withMinimizedDfa(true).withProgress(with::add)).compile(bundled("calc"), "c");
        new GrammarCompiler(CompilerOptions.defaults().withProgress(without::add)).compile(bundled("calc"), "c");
        assertEquals(without.size() + 1, with.size(), with.toString());
        assertTrue(with.stream().anyMatch(l -> l.startsWith("Minimizing lexer DFA...done (")));
        assertTrue(without.stream().noneMatch(l -> l.startsWith("Minimizing")));
    }

    @Test
    void theDotDiagramShowsTheMinimizedAutomaton() {
        String text = bundled("tmpl");
        String plain = new GrammarCompiler(CompilerOptions.defaults().withDebugInfo(true)).compile(text, "t").debug().orElseThrow().dfaDot();
        String minimized = new GrammarCompiler(CompilerOptions.defaults().withDebugInfo(true).withMinimizedDfa(true))
                .compile(text, "t").debug().orElseThrow().dfaDot();
        assertEquals(13, distinctStatesIn(plain));
        assertEquals(11, distinctStatesIn(minimized));
    }

    private static int distinctStatesIn(String dot) {
        return (int) java.util.regex.Pattern.compile("\"S_(\\d+)[\":]").matcher(dot).results()
                .map(m -> m.group(1)).distinct().count();
    }

    // ---- same behaviour ------------------------------------------------------------------------------

    @Test
    void theMinimizedTablesAcceptAndRejectExactlyAsBefore() {
        for (String name : BUNDLED) {
            for (boolean gold : new boolean[] {false, true}) {
                Language plain = new GrammarCompiler(CompilerOptions.defaults().withGoldCompatibility(gold)).compile(bundled(name), "t").language();
                Language minimized = new GrammarCompiler(CompilerOptions.defaults().withGoldCompatibility(gold).withMinimizedDfa(true))
                        .compile(bundled(name), "t").language();
                var difference = LanguageEquivalence.difference(minimized, plain);
                assertFalse(difference.isPresent(), name + " gold=" + gold + ": " + difference.orElse(""));
            }
        }
    }

    private static String describe(LexResult result) {
        StringBuilder sb = new StringBuilder();
        for (Token t : result.tokens()) {
            sb.append(t.name()).append('|').append(t.srcIndexStart()).append('-').append(t.srcIndexEnd())
                    .append('|').append(t.toString(TokenToStringMode.FULL)).append('\n');
        }
        result.errors().forEach(e -> sb.append(e).append('\n'));
        return sb.toString();
    }

    /** Lexes many random strings with both tables; every token, position and error must agree. */
    private static void fuzz(String grammarText, String alphabet, int samples) {
        GoldEngine plain = GoldEngine.of(language(grammarText, false));
        GoldEngine minimized = GoldEngine.of(language(grammarText, true));
        Random random = new Random(20240607);
        int withErrors = 0;
        for (int i = 0; i < samples; i++) {
            StringBuilder sb = new StringBuilder();
            for (int n = random.nextInt(14); n > 0; n--) {
                sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
            }
            String input = sb.toString();
            LexResult expected = plain.lex(input, "f");
            LexResult actual = minimized.lex(input, "f");
            assertEquals(describe(expected), describe(actual), "input: " + input.replace("\n", "\\n"));
            withErrors += expected.hasErrors() ? 1 : 0;
        }
        assertTrue(withErrors > samples / 20, "the fuzz test should provoke lexical errors; only " + withErrors);
    }

    @Test
    void lexingIsIdenticalOnRandomInputWithSharedPrefixesAndErrors() {
        fuzz(grammar(
                "\"Start Symbol\" = <S>",
                "Id = {Letter}{AlphaNumeric}*",
                "Num = {Digit}+ ('.' {Digit}+)?",
                "<S> ::= 'if' Id | 'while' Id | Num '<=' Num | Num '<' Num | '<>' | '<<<' | Id | 'whale' | 'wheel'"),
                "ifwhale1234.<=>_ \n$e", 4000);
    }

    @Test
    void lexingIsIdenticalWhenAPrefixLeadsNowhere() {
        // "abcx" and "abcy" are dead ends: the error token must still cover the same text.
        fuzz(grammar("\"Case Sensitive\" = True", "\"Start Symbol\" = <S>", "T = 'abcd' | 'abcde' | 'abfgh'", "<S> ::= T"),
                "abcdefgh ?", 4000);
    }

    @Test
    void lexingWithTheLargeDLexerIsIdentical() {
        fuzz(bundled("dlex"), "abcx/*+-=<>!&|.019 '\"\\\n_", 1500);
    }

    // ---- really minimal -------------------------------------------------------------------------------

    /** The transitions of a state as sorted {start, end, target} triples. */
    private static List<int[]> segments(Language language, DfaState state) {
        List<int[]> segments = new ArrayList<>();
        for (DfaEdge edge : state.edges()) {
            for (CharSet.Range range : language.charSet(edge.charSetIndex()).ranges()) {
                segments.add(new int[] {range.start(), range.end(), edge.targetStateIndex()});
            }
        }
        segments.sort((a, b) -> Integer.compare(a[0], b[0]));
        return segments;
    }

    private static int targetAt(List<int[]> segments, int codePoint) {
        for (int[] s : segments) {
            if (codePoint >= s[0] && codePoint <= s[1]) {
                return s[2];
            }
        }
        return -1;
    }

    /**
     * The number of groups of states that cannot be told apart, found with the textbook table-filling method (an
     * independent implementation from the minimizer): a pair is distinguishable if the states accept different
     * terminals, or one has a transition the other lacks, or some character leads to a distinguishable pair.
     */
    private static int indistinguishableGroups(Language language) {
        int n = language.dfaStates().size();
        List<List<int[]>> segments = new ArrayList<>();
        List<TreeSet<Integer>> boundaries = new ArrayList<>();
        for (DfaState state : language.dfaStates()) {
            List<int[]> s = segments(language, state);
            segments.add(s);
            TreeSet<Integer> b = new TreeSet<>();
            s.forEach(seg -> {
                b.add(seg[0]);
                b.add(seg[1] + 1);
            });
            boundaries.add(b);
        }
        boolean[][] distinguishable = new boolean[n][n];
        for (int p = 0; p < n; p++) {
            for (int q = 0; q < n; q++) {
                DfaState a = language.dfaState(p);
                DfaState b = language.dfaState(q);
                distinguishable[p][q] = (a.accept() ? a.acceptSymbolIndex() : -1) != (b.accept() ? b.acceptSymbolIndex() : -1);
            }
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int p = 0; p < n; p++) {
                for (int q = p + 1; q < n; q++) {
                    if (distinguishable[p][q]) {
                        continue;
                    }
                    TreeSet<Integer> points = new TreeSet<>(boundaries.get(p));
                    points.addAll(boundaries.get(q));
                    for (int point : points) {
                        int tp = targetAt(segments.get(p), point);
                        int tq = targetAt(segments.get(q), point);
                        if ((tp < 0) != (tq < 0) || (tp >= 0 && distinguishable[tp][tq])) {
                            distinguishable[p][q] = true;
                            distinguishable[q][p] = true;
                            changed = true;
                            break;
                        }
                    }
                }
            }
        }
        boolean[] counted = new boolean[n];
        int groups = 0;
        for (int p = 0; p < n; p++) {
            if (!counted[p]) {
                groups++;
                for (int q = p; q < n; q++) {
                    if (!distinguishable[p][q]) {
                        counted[q] = true;
                    }
                }
            }
        }
        return groups;
    }

    @Test
    void theNumberOfMergedStatesIsExactlyTheNumberOfIndistinguishableGroups() {
        for (String name : List.of("calc", "tmpl", "grm", "grmp")) {
            Language plain = language(bundled(name), false);
            Language minimized = language(bundled(name), true);
            assertEquals(indistinguishableGroups(plain), minimized.dfaStates().size(), name + ": not the smallest possible");
            assertEquals(minimized.dfaStates().size(), indistinguishableGroups(minimized), name + ": states could still be merged");
        }
    }

    @Test
    void minimizingTwiceChangesNothing() {
        for (String name : BUNDLED) {
            Language once = language(bundled(name), true);
            DfaResult again = DfaMinimizer.minimize(new DfaResult(once.dfaStates(), once.charSets(), once.initialDfaState(), List.of()));
            assertEquals(once.dfaStates(), again.table(), name);
            assertEquals(once.charSets(), again.charSets(), name);
            assertEquals(once.initialDfaState(), again.initialState(), name);
        }
    }

    @Test
    void overlappingEdgesAreRejected() {
        DfaState broken = new DfaState(false, -1, List.of(new DfaEdge(0, 0), new DfaEdge(1, 0)));
        DfaResult dfa = new DfaResult(List.of(broken), List.of(CharSet.of("ab"), CharSet.of("bc")), 0, List.of());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> DfaMinimizer.minimize(dfa));
        assertTrue(e.getMessage().contains("overlap"), e.getMessage());
    }
}
