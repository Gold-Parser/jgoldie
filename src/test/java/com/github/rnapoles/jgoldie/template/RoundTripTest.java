package com.github.rnapoles.jgoldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.LalrState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Proves that the variables of every block carry the complete, correct contents of every table: a template
 * writes out the whole language as text, the text is parsed back into a {@link Language}, and the copy must
 * equal the original.
 */
class RoundTripTest {
    private static final String SEP = "\u0001";

    private static final String DUMP = String.join("\n",
            "##PARAMETERS",
            "P" + SEP + "%Name%" + SEP + "%Version%" + SEP + "%Author%" + SEP + "%About%" + SEP + "%CaseSensitive%" + SEP + "%StartSymbol%",
            "##END-PARAMETERS",
            "##SYMBOL-TABLE",
            "##SYMBOLS",
            "S" + SEP + "%Index%" + SEP + "%Kind%" + SEP + "%Name%",
            "##END-SYMBOLS",
            "##END-SYMBOL-TABLE",
            "##CHAR-SET-TABLE",
            "##DELIMITER ','",
            "##CHAR-SETS",
            "C" + SEP + "%Index%" + SEP + "%CharCount%" + SEP + "%Chars.List%",
            "##END-CHAR-SETS",
            "##END-CHAR-SET-TABLE",
            "##RULES",
            "R" + SEP + "%Index%" + SEP + "%NonterminalIndex%" + SEP + "%SymbolCount%",
            "##RULE-SYMBOLS",
            "r" + SEP + "%SymbolIndex%",
            "##END-RULE-SYMBOLS",
            "##END-RULES",
            "##DFA-TABLE",
            "I" + SEP + "%InitialState%",
            "##DFA-STATES",
            "D" + SEP + "%Index%" + SEP + "%AcceptIndex%" + SEP + "%EdgeCount%",
            "##DFA-EDGES",
            "E" + SEP + "%CharSetIndex%" + SEP + "%Target%",
            "##END-DFA-EDGES",
            "##END-DFA-STATES",
            "##END-DFA-TABLE",
            "##LALR-TABLE",
            "J" + SEP + "%InitialState%",
            "##LALR-STATES",
            "L" + SEP + "%Index%" + SEP + "%ActionCount%",
            "##LALR-ACTIONS",
            "A" + SEP + "%Action%" + SEP + "%SymbolIndex%" + SEP + "%Value%",
            "##END-LALR-ACTIONS",
            "##END-LALR-STATES",
            "##END-LALR-TABLE",
            "");

    /**
     * Rebuilds a language from the dump. Each item's header line declares how many child lines follow
     * (a rule's symbol count, a state's edge or action count), and exactly that many are consumed, so a wrong
     * count or a stray line makes the read fail.
     */
    private static final class Reader {
        private final String[] lines;
        private int position;

        Reader(String dump) {
            this.lines = dump.split("\n");
        }

        private String[] next(String expectedTag) {
            String[] fields = lines[position++].split(SEP, -1);
            assertEquals(expectedTag, fields[0], "line " + position + ": " + String.join("|", fields));
            return fields;
        }

        Language language() {
            Language.Builder builder = new Language.Builder();
            List<Symbol> symbols = new ArrayList<>();
            List<CharSet> charSets = new ArrayList<>();
            List<Rule> rules = new ArrayList<>();
            List<DfaState> dfa = new ArrayList<>();
            List<LalrState> lalr = new ArrayList<>();

            while (position < lines.length) {
                String tag = lines[position].split(SEP, -1)[0];
                switch (tag) {
                    case "P" -> parameters(builder);
                    case "S" -> symbols.add(symbol());
                    case "C" -> charSets.add(charSet());
                    case "R" -> rules.add(rule());
                    case "I" -> builder.initialDfaState(Integer.parseInt(next("I")[1]));
                    case "D" -> dfa.add(dfaState());
                    case "J" -> builder.initialLalrState(Integer.parseInt(next("J")[1]));
                    case "L" -> lalr.add(lalrState());
                    default -> throw new IllegalStateException("Unexpected line: " + lines[position]);
                }
            }
            return builder.symbols(symbols).charSets(charSets).rules(rules).dfaStates(dfa).lalrStates(lalr).build();
        }

        private void parameters(Language.Builder builder) {
            String[] f = next("P");
            builder.name(f[1]).version(f[2]).author(f[3]).about(f[4])
                    .caseSensitive(f[5].equals("True")).startSymbolIndex(Integer.parseInt(f[6]));
        }

        private Symbol symbol() {
            String[] f = next("S");
            SymbolType type = SymbolType.fromCode(Integer.parseInt(f[2]));
            return new Symbol(type == SymbolType.NON_TERMINAL ? "<" + f[3] + ">" : f[3], type, Integer.parseInt(f[1]));
        }

        private CharSet charSet() {
            String[] f = next("C");
            int[] codePoints = f[3].isEmpty() ? new int[0]
                    : java.util.Arrays.stream(f[3].split(", ")).mapToInt(Integer::parseInt).toArray();
            assertEquals(Integer.parseInt(f[2]), codePoints.length, "CharCount of set " + f[1]);
            return CharSet.ofCodePoints(codePoints);
        }

        private Rule rule() {
            String[] f = next("R");
            List<Integer> body = new ArrayList<>();
            for (int i = Integer.parseInt(f[3]); i > 0; i--) {
                body.add(Integer.parseInt(next("r")[1]));
            }
            return new Rule(Integer.parseInt(f[2]), body);
        }

        private DfaState dfaState() {
            String[] f = next("D");
            int accept = Integer.parseInt(f[2]);
            List<DfaEdge> edges = new ArrayList<>();
            for (int i = Integer.parseInt(f[3]); i > 0; i--) {
                String[] e = next("E");
                edges.add(new DfaEdge(Integer.parseInt(e[1]), Integer.parseInt(e[2])));
            }
            return new DfaState(accept != -1, accept, edges);
        }

        private LalrState lalrState() {
            String[] f = next("L");
            List<LalrAction> actions = new ArrayList<>();
            for (int i = Integer.parseInt(f[2]); i > 0; i--) {
                String[] a = next("A");
                actions.add(new LalrAction(Integer.parseInt(a[2]),
                        LalrActionType.fromCode(Integer.parseInt(a[1])), Integer.parseInt(a[3])));
            }
            return new LalrState(actions);
        }
    }

    private static void check(String name) {
        Language original = Fixtures.cgt(name);
        String dump = Fixtures.expand(DUMP, original);
        Language copy = new Reader(dump).language();

        assertEquals(original.name(), copy.name(), name);
        assertEquals(original.version(), copy.version(), name);
        assertEquals(original.author(), copy.author(), name);
        assertEquals(original.about(), copy.about(), name);
        assertEquals(original.caseSensitive(), copy.caseSensitive(), name);
        assertEquals(original.startSymbolIndex(), copy.startSymbolIndex(), name);
        assertEquals(original.initialDfaState(), copy.initialDfaState(), name);
        assertEquals(original.initialLalrState(), copy.initialLalrState(), name);
        assertEquals(original.symbols(), copy.symbols(), name);
        assertEquals(original.charSets(), copy.charSets(), name);
        assertEquals(original.rules(), copy.rules(), name);
        assertEquals(original.dfaStates(), copy.dfaStates(), name);
        assertEquals(original.lalrStates(), copy.lalrStates(), name);
    }

    @Test
    void calcSurvivesTheTrip() {
        check("calc");
    }

    @Test
    void theGrammarLanguageSurvivesTheTrip() {
        check("grm");
    }

    @Test
    void theTemplateGrammarSurvivesTheTrip() {
        check("tmpl");
    }

    @Test
    void aLargeLexerSurvivesTheTrip() {
        check("dlex"); // 737 DFA states, 175 character sets, 202 parser states
    }
}
