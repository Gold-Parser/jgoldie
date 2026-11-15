package com.semitwist.goldie.pebble;

import com.semitwist.goldie.model.CharSet;
import com.semitwist.goldie.model.DfaEdge;
import com.semitwist.goldie.model.DfaState;
import com.semitwist.goldie.model.LalrAction;
import com.semitwist.goldie.model.LalrState;
import com.semitwist.goldie.model.Language;
import com.semitwist.goldie.model.Rule;
import com.semitwist.goldie.model.Symbol;
import com.semitwist.goldie.template.IdentifierGenerator;
import com.semitwist.goldie.template.IdentifierSettings;
import com.semitwist.goldie.template.Identifiers;
import com.semitwist.goldie.template.SymbolDescriptions;
import com.semitwist.goldie.template.XmlText;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the variables a Pebble template can use, from a compiled {@link Language}. Everything is plain
 * {@code Map}, {@code List}, {@code String}, {@code Integer} and {@code Boolean}, so Pebble reads it with no
 * reflection surprises. The "XML" variants are encoded as in {@code %Name.XML%} of a {@code .pgt} template.
 *
 * <pre>
 * grammar     name nameXml version versionXml author authorXml about aboutXml caseSensitive startSymbol
 *             startSymbolName filename
 * output      file fileBase filePath path                      (empty unless an output file was given)
 * symbols[]   index indexPadded kind kindName name nameXml description descriptionXml id idPadded words
 * rules[]     index indexPadded nonterminalIndex nonterminal symbolCount symbolIndices description
 *             descriptionXml id idPadded words
 * charSets[]  index count chars[] ranges[]{start end} xml
 * dfa         initialState  states[]{index acceptIndex edgeCount edges[]{charSetIndex target}}
 * lalr        initialState  states[]{index actionCount actions[]{action actionName symbolIndex value}}
 * </pre>
 * {@code id} and {@code idPadded} use the identifier settings given to {@link #build}; {@code *Padded} values
 * are padded to the widest entry of their table (numbers on the left, identifiers on the right).
 */
public final class PebbleModel {

    private PebbleModel() {}

    public static Map<String, Object> build(Language language, Path outputFile, IdentifierSettings identifierSettings) {
        Identifiers ids = IdentifierGenerator.generate(language, identifierSettings);

        Map<String, Object> model = new LinkedHashMap<>();
        model.put("grammar", grammar(language));
        model.put("output", output(outputFile));
        model.put("symbols", symbols(language, ids));
        model.put("rules", rules(language, ids));
        model.put("charSets", charSets(language));
        model.put("dfa", dfa(language));
        model.put("lalr", lalr(language));
        return model;
    }

    private static Map<String, Object> grammar(Language l) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("name", l.name());
        m.put("nameXml", XmlText.encode(l.name()));
        m.put("version", l.version());
        m.put("versionXml", XmlText.encode(l.version()));
        m.put("author", l.author());
        m.put("authorXml", XmlText.encode(l.author()));
        m.put("about", l.about());
        m.put("aboutXml", XmlText.encode(l.about()));
        m.put("caseSensitive", l.caseSensitive());
        m.put("startSymbol", l.startSymbolIndex());
        m.put("startSymbolName", IdentifierGenerator.plainName(l.startSymbol()));
        m.put("filename", l.filename());
        return m;
    }

    private static Map<String, Object> output(Path file) {
        String fileName = file == null || file.getFileName() == null ? "" : file.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        Path folder = file == null ? null : file.getParent();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("file", fileName);
        m.put("fileBase", dot > 0 ? fileName.substring(0, dot) : fileName);
        m.put("filePath", file == null ? "" : file.toString());
        m.put("path", folder == null ? "" : folder + File.separator);
        return m;
    }

    private static List<Object> symbols(Language l, Identifiers ids) {
        int indexWidth = widthOfLargest(l.symbols().size());
        int idWidth = ids.longestSymbol();
        List<Object> list = new ArrayList<>(l.symbols().size());
        for (int i = 0; i < l.symbols().size(); i++) {
            Symbol symbol = l.symbol(i);
            String plain = IdentifierGenerator.plainName(symbol);
            String description = SymbolDescriptions.of(symbol);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("index", i);
            m.put("indexPadded", padLeft(Integer.toString(i), indexWidth));
            m.put("kind", symbol.type().code());
            m.put("kindName", symbol.type().displayName());
            m.put("name", plain);
            m.put("nameXml", XmlText.encode(plain));
            m.put("description", description);
            m.put("descriptionXml", XmlText.encode(description));
            m.put("id", ids.symbols().get(i));
            m.put("idPadded", padRight(ids.symbols().get(i), idWidth));
            m.put("words", IdentifierGenerator.words(plain));
            list.add(m);
        }
        return list;
    }

    private static List<Object> rules(Language l, Identifiers ids) {
        int indexWidth = widthOfLargest(l.rules().size());
        int idWidth = ids.longestRule();
        List<Object> list = new ArrayList<>(l.rules().size());
        for (int i = 0; i < l.rules().size(); i++) {
            Rule rule = l.rule(i);
            String description = SymbolDescriptions.of(l, rule);
            String head = IdentifierGenerator.plainName(l.symbol(rule.symbolIndex()));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("index", i);
            m.put("indexPadded", padLeft(Integer.toString(i), indexWidth));
            m.put("nonterminalIndex", rule.symbolIndex());
            m.put("nonterminal", head);
            m.put("symbolCount", rule.subSymbolIndices().size());
            m.put("symbolIndices", new ArrayList<>(rule.subSymbolIndices()));
            m.put("description", description);
            m.put("descriptionXml", XmlText.encode(description));
            m.put("id", ids.rules().get(i));
            m.put("idPadded", padRight(ids.rules().get(i), idWidth));
            m.put("words", ruleWords(l, rule));
            list.add(m);
        }
        return list;
    }

    /** The words of the rule's head followed by those of its terminals, as in the generated rule identifier. */
    private static List<String> ruleWords(Language l, Rule rule) {
        List<String> words = new ArrayList<>(IdentifierGenerator.words(IdentifierGenerator.plainName(l.symbol(rule.symbolIndex()))));
        for (int index : rule.subSymbolIndices()) {
            Symbol symbol = l.symbol(index);
            if (symbol.type() != com.semitwist.goldie.model.SymbolType.NON_TERMINAL) {
                words.addAll(IdentifierGenerator.words(symbol.name()));
            }
        }
        return words;
    }

    private static List<Object> charSets(Language l) {
        List<Object> list = new ArrayList<>(l.charSets().size());
        for (int i = 0; i < l.charSets().size(); i++) {
            CharSet set = l.charSet(i);
            int[] codePoints = set.toCodePoints();
            List<Object> chars = new ArrayList<>(codePoints.length);
            StringBuilder xml = new StringBuilder();
            for (int codePoint : codePoints) {
                chars.add(codePoint);
                XmlText.append(xml, codePoint);
            }
            List<Object> ranges = new ArrayList<>();
            for (CharSet.Range range : set.ranges()) {
                Map<String, Object> r = new LinkedHashMap<>();
                r.put("start", range.start());
                r.put("end", range.end());
                ranges.add(r);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("index", i);
            m.put("count", codePoints.length);
            m.put("chars", chars);
            m.put("ranges", ranges);
            m.put("xml", xml.toString());
            list.add(m);
        }
        return list;
    }

    private static Map<String, Object> dfa(Language l) {
        List<Object> states = new ArrayList<>(l.dfaStates().size());
        for (int i = 0; i < l.dfaStates().size(); i++) {
            DfaState state = l.dfaState(i);
            List<Object> edges = new ArrayList<>(state.edges().size());
            for (DfaEdge edge : state.edges()) {
                Map<String, Object> e = new LinkedHashMap<>();
                e.put("charSetIndex", edge.charSetIndex());
                e.put("target", edge.targetStateIndex());
                edges.add(e);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("index", i);
            m.put("acceptIndex", state.accept() ? state.acceptSymbolIndex() : -1);
            m.put("edgeCount", state.edges().size());
            m.put("edges", edges);
            states.add(m);
        }
        Map<String, Object> dfa = new LinkedHashMap<>();
        dfa.put("initialState", l.initialDfaState());
        dfa.put("states", states);
        return dfa;
    }

    private static Map<String, Object> lalr(Language l) {
        List<Object> states = new ArrayList<>(l.lalrStates().size());
        for (int i = 0; i < l.lalrStates().size(); i++) {
            LalrState state = l.lalrState(i);
            List<Object> actions = new ArrayList<>(state.actions().size());
            for (LalrAction action : state.actions()) {
                Map<String, Object> a = new LinkedHashMap<>();
                a.put("action", action.type().code());
                a.put("actionName", actionName(action));
                a.put("symbolIndex", action.symbolId());
                a.put("value", action.target());
                actions.add(a);
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("index", i);
            m.put("actionCount", state.actions().size());
            m.put("actions", actions);
            states.add(m);
        }
        Map<String, Object> lalr = new LinkedHashMap<>();
        lalr.put("initialState", l.initialLalrState());
        lalr.put("states", states);
        return lalr;
    }

    /** The names from the format description's "Action Details" table. */
    private static String actionName(LalrAction action) {
        return switch (action.type()) {
            case SHIFT -> "Shift";
            case REDUCE -> "Reduce Rule";
            case GOTO -> "Goto";
            case ACCEPT -> "Accept";
        };
    }

    private static int widthOfLargest(int count) {
        return Integer.toString(Math.max(count - 1, 0)).length();
    }

    private static String padRight(String text, int width) {
        return text.length() >= width ? text : text + " ".repeat(width - text.length());
    }

    private static String padLeft(String text, int width) {
        return text.length() >= width ? text : " ".repeat(width - text.length()) + text;
    }
}
