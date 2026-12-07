package com.github.rnapoles.jgoldie.pebble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.pebble.PebbleModel;
import com.github.rnapoles.jgoldie.template.pgt.IdCase;
import com.github.rnapoles.jgoldie.template.pgt.IdentifierSettings;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PebbleModelTest {
    private final Language calc = new GrammarCompiler().compileFile(Path.of("lang", "calc.grm")).language();
    private final Map<String, Object> model = PebbleModel.build(calc, null, IdentifierSettings.defaults());

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object value) {
        return (List<Object>) value;
    }

    @Test
    void grammarVariables() {
        Map<String, Object> grammar = map(model.get("grammar"));
        assertEquals("Calc", grammar.get("name"));
        assertEquals("0.01", grammar.get("version"));
        assertEquals("GOLD Parser Builder and Nick Sabalausky", grammar.get("author"));
        assertEquals("Basic Calculator Grammar", grammar.get("about"));
        assertEquals(false, grammar.get("caseSensitive"));
        assertEquals(10, grammar.get("startSymbol"));
        assertEquals("Add Exp", grammar.get("startSymbolName"));
    }

    @Test
    void symbolVariables() {
        List<Object> symbols = list(model.get("symbols"));
        assertEquals(14, symbols.size());

        Map<String, Object> lparen = map(symbols.get(4));
        assertEquals(4, lparen.get("index"));
        assertEquals(" 4", lparen.get("indexPadded"));
        assertEquals(1, lparen.get("kind"));
        assertEquals("Terminal", lparen.get("kindName"));
        assertEquals("(", lparen.get("name"));
        assertEquals("'('", lparen.get("description"));
        assertEquals("&apos;(&apos;", lparen.get("descriptionXml"));
        assertEquals("Symbol_Lparen", lparen.get("id"));
        assertEquals(List.of("LParen"), lparen.get("words"));

        Map<String, Object> addExp = map(symbols.get(10));
        assertEquals("Add Exp", addExp.get("name"));
        assertEquals("<Add Exp>", addExp.get("description"));
        assertEquals("&lt;Add Exp&gt;", addExp.get("descriptionXml"));
        assertEquals(0, addExp.get("kind"));
        assertEquals("Symbol_Add_Exp", addExp.get("id"));
        assertEquals(List.of("Add", "Exp"), addExp.get("words"));
    }

    @Test
    void paddedValuesLineUpTheTable() {
        List<Object> symbols = list(model.get("symbols"));
        int widest = symbols.stream().mapToInt(s -> ((String) map(s).get("id")).length()).max().orElseThrow();
        for (Object symbol : symbols) {
            Map<String, Object> m = map(symbol);
            assertEquals(widest, ((String) m.get("idPadded")).length());
            assertEquals(2, ((String) m.get("indexPadded")).length());
            assertEquals(m.get("id"), ((String) m.get("idPadded")).stripTrailing());
        }
    }

    @Test
    void ruleVariables() {
        List<Object> rules = list(model.get("rules"));
        assertEquals(10, rules.size());
        Map<String, Object> first = map(rules.get(0));
        assertEquals(0, first.get("index"));
        assertEquals(10, first.get("nonterminalIndex"));
        assertEquals("Add Exp", first.get("nonterminal"));
        assertEquals(3, first.get("symbolCount"));
        assertEquals(List.of(10, 8, 11), first.get("symbolIndices"));
        assertEquals("<Add Exp> ::= <Add Exp> '+' <Mult Exp>", first.get("description"));
        assertEquals("Rule_Add_Exp_Plus", first.get("id"));
        assertEquals(List.of("Add", "Exp", "Plus"), first.get("words"));
    }

    @Test
    void characterSetVariables() {
        List<Object> sets = list(model.get("charSets"));
        assertEquals(8, sets.size());
        Map<String, Object> whitespace = map(sets.get(0));
        assertEquals(7, whitespace.get("count"));
        assertEquals(List.of(9, 10, 11, 12, 13, 32, 160), whitespace.get("chars"));
        assertEquals(List.of(Map.of("start", 9, "end", 13), Map.of("start", 32, "end", 32), Map.of("start", 160, "end", 160)),
                whitespace.get("ranges"));
        assertEquals("&#9;&#10;&#11;&#12;&#13; &#160;", whitespace.get("xml"));
    }

    @Test
    void parserTableVariables() {
        Map<String, Object> dfa = map(model.get("dfa"));
        assertEquals(0, dfa.get("initialState"));
        assertEquals(9, list(dfa.get("states")).size());
        Map<String, Object> state1 = map(list(dfa.get("states")).get(1));
        assertEquals(2, state1.get("acceptIndex"));
        assertEquals(1, state1.get("edgeCount"));
        assertEquals(Map.of("charSetIndex", 0, "target", 1), map(list(state1.get("edges")).get(0)));
        assertEquals(-1, map(list(dfa.get("states")).get(0)).get("acceptIndex"));

        Map<String, Object> lalr = map(model.get("lalr"));
        assertEquals(19, list(lalr.get("states")).size());
        Map<String, Object> firstAction = map(list(map(list(lalr.get("states")).get(0)).get("actions")).get(0));
        assertEquals(Map.of("action", 3, "actionName", "Goto", "symbolIndex", 10, "value", 4), firstAction);
        assertTrue(list(lalr.get("states")).stream().anyMatch(s -> list(map(s).get("actions")).stream()
                .anyMatch(a -> "Accept".equals(map(a).get("actionName")))));
    }

    @Test
    void outputVariablesComeFromTheTargetFile() {
        Path target = Path.of("some", "dir", "Out.cs");
        Map<String, Object> output = map(PebbleModel.build(calc, target, IdentifierSettings.defaults()).get("output"));
        assertEquals("Out.cs", output.get("file"));
        assertEquals("Out", output.get("fileBase"));
        assertEquals(target.toString(), output.get("filePath"));
        assertEquals(Path.of("some", "dir") + java.io.File.separator, output.get("path"));

        Map<String, Object> none = map(model.get("output"));
        assertEquals(Map.of("file", "", "fileBase", "", "filePath", "", "path", ""), none);
    }

    @Test
    void identifierSettingsDecideTheIds() {
        IdentifierSettings upper = new IdentifierSettings(IdCase.UPPER, "-", "S", "R");
        Map<String, Object> custom = PebbleModel.build(calc, null, upper);
        assertEquals("S-LPAREN", map(list(custom.get("symbols")).get(4)).get("id"));
        assertEquals("R-ADD-EXP-PLUS", map(list(custom.get("rules")).get(0)).get("id"));
    }

    @Test
    void theModelIsMadeOfPlainValuesOnly() {
        assertPlain(model, "model");
    }

    private static void assertPlain(Object value, String path) {
        if (value instanceof Map<?, ?> map) {
            map.forEach((k, v) -> {
                assertTrue(k instanceof String, path + " has a non-String key");
                assertPlain(v, path + "." + k);
            });
        } else if (value instanceof List<?> items) {
            for (int i = 0; i < items.size() && i < 50; i++) {
                assertPlain(items.get(i), path + "[" + i + "]");
            }
        } else {
            assertTrue(value instanceof String || value instanceof Integer || value instanceof Boolean,
                    path + " is a " + (value == null ? "null" : value.getClass()));
        }
    }
}
