package com.github.rnapoles.jgoldie.template.pgt;

import com.github.rnapoles.jgoldie.model.SymbolDescriptions;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The variables each kind of block offers, as documented for the format. Each block type has one
 * {@link BlockBinding}; supporting a new block means registering one more entry here.
 */
final class BlockBindings {

    private BlockBindings() {}

    /** A binding built from two functions. */
    private record Binding(Function<BlockBinding.Context, List<BlockBinding.Row>> rows,
                           Function<BlockBinding.Context, Map<String, Supplier<String>>> table) implements BlockBinding {
        @Override
        public List<Row> rows(Context context) {
            return rows.apply(context);
        }

        @Override
        public Map<String, Supplier<String>> tableVariables(Context context) {
            return table.apply(context);
        }
    }

    static Map<BlockType, BlockBinding> standard() {
        Map<BlockType, BlockBinding> bindings = new EnumMap<>(BlockType.class);
        bindings.put(BlockType.PARAMETERS, new Binding(c -> List.of(new BlockBinding.Row(null, parameters(c))), c -> Map.of()));

        bindings.put(BlockType.SYMBOL_TABLE, wrapper(c -> symbolTable(c)));
        bindings.put(BlockType.SYMBOLS, new Binding(BlockBindings::symbolRows, BlockBindings::symbolTable));
        bindings.put(BlockType.RULE_TABLE, wrapper(c -> ruleTable(c)));
        bindings.put(BlockType.RULES, new Binding(BlockBindings::ruleRows, BlockBindings::ruleTable));
        bindings.put(BlockType.RULE_SYMBOLS, new Binding(BlockBindings::ruleSymbolRows, c -> Map.of()));

        bindings.put(BlockType.CHAR_SET_TABLE, wrapper(c -> charSetTable(c)));
        bindings.put(BlockType.CHAR_SETS, new Binding(BlockBindings::charSetRows, BlockBindings::charSetTable));
        bindings.put(BlockType.CHARS, new Binding(BlockBindings::charRows, c -> Map.of()));

        bindings.put(BlockType.DFA_TABLE, wrapper(c -> dfaTable(c)));
        bindings.put(BlockType.DFA_STATES, new Binding(BlockBindings::dfaStateRows, BlockBindings::dfaTable));
        bindings.put(BlockType.DFA_EDGES, new Binding(BlockBindings::dfaEdgeRows, c -> Map.of()));

        bindings.put(BlockType.LALR_TABLE, wrapper(c -> lalrTable(c)));
        bindings.put(BlockType.LALR_STATES, new Binding(BlockBindings::lalrStateRows, BlockBindings::lalrTable));
        bindings.put(BlockType.LALR_ACTIONS, new Binding(BlockBindings::lalrActionRows, c -> Map.of()));
        return bindings;
    }

    /** A {@code ##X-TABLE} block: it appears once and offers the table-wide variables. */
    private static BlockBinding wrapper(Function<BlockBinding.Context, Map<String, Supplier<String>>> table) {
        return new Binding(c -> List.of(new BlockBinding.Row(null, table.apply(c))), table);
    }

    // ---- variable-map helper -------------------------------------------------------------------------

    private static final class Vars {
        private final Map<String, Supplier<String>> map = new HashMap<>();

        Vars put(String name, String value) {
            map.put(name, () -> value);
            return this;
        }

        Vars put(String name, int value) {
            return put(name, Integer.toString(value));
        }

        Vars lazy(String name, Supplier<String> value) {
            map.put(name, value);
            return this;
        }

        Map<String, Supplier<String>> build() {
            return map;
        }
    }

    private static String padRight(String text, int width) {
        return text.length() >= width ? text : text + " ".repeat(width - text.length());
    }

    private static String padLeft(String text, int width) {
        return text.length() >= width ? text : " ".repeat(width - text.length()) + text;
    }

    private static int digitsOf(int largestValue) {
        return Integer.toString(Math.max(largestValue, 0)).length();
    }

    // ---- ##PARAMETERS ------------------------------------------------------------------------------

    /**
     * A yes/no value as text: {@code ##TRUE-VALUE} / {@code ##FALSE-VALUE} when the template set one, else
     * {@code True} / {@code False}. (The real tool reads these settings but never uses them; they exist for
     * its GOLD 5 group table. Here they apply to the one boolean variable this project has, {@code %CaseSensitive%}.)
     */
    private static String booleanText(RenderSettings settings, boolean value) {
        String configured = value ? settings.trueValue() : settings.falseValue();
        return !configured.isEmpty() ? configured : value ? "True" : "False";
    }

    /**
     * A grammar property that the grammar never set shows {@code ##UNSET-VALUE} when the template set one. A
     * property counts as unset when it is blank or has the {@code (Unknown)} placeholder that GOLD (and this
     * project's compiler) store for a missing one; without that setting nothing changes.
     */
    private static String unsetOr(RenderSettings settings, String value) {
        boolean unset = value == null || value.isEmpty() || value.equals("(Unknown)");
        return unset && !settings.unsetValue().isEmpty() ? settings.unsetValue() : value;
    }

    private static Map<String, Supplier<String>> parameters(BlockBinding.Context c) {
        Language l = c.language();
        RenderSettings s = c.settings();
        Vars v = new Vars()
                .put("about", unsetOr(s, l.about())).lazy("about.xml", () -> XmlText.encode(unsetOr(s, l.about())))
                .lazy("about.java", () -> JavaEscape.apply(unsetOr(s, l.about())))
                .put("author", unsetOr(s, l.author())).lazy("author.xml", () -> XmlText.encode(unsetOr(s, l.author())))
                .lazy("author.java", () -> JavaEscape.apply(unsetOr(s, l.author())))
                .put("casesensitive", booleanText(s, l.caseSensitive()))
                .put("name", unsetOr(s, l.name())).lazy("name.xml", () -> XmlText.encode(unsetOr(s, l.name())))
                .lazy("name.java", () -> JavaEscape.apply(unsetOr(s, l.name())))
                .put("startsymbol", l.startSymbolIndex())
                .put("version", unsetOr(s, l.version())).lazy("version.xml", () -> XmlText.encode(unsetOr(s, l.version())))
                .lazy("version.java", () -> JavaEscape.apply(unsetOr(s, l.version())));

        Path file = c.outputFile();
        String fileName = file == null || file.getFileName() == null ? "" : file.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        Path folder = file == null ? null : file.getParent();
        return v.put("outputfile", fileName)
                .put("outputfilebase", dot > 0 ? fileName.substring(0, dot) : fileName)
                .put("outputfilepath", file == null ? "" : file.toString())
                .put("outputpath", folder == null ? "" : folder + File.separator)
                .build();
    }

    // ---- symbols -------------------------------------------------------------------------------------

    private static Map<String, Supplier<String>> symbolTable(BlockBinding.Context c) {
        return new Vars().put("count", c.language().symbols().size()).build();
    }

    private static List<BlockBinding.Row> symbolRows(BlockBinding.Context c) {
        Language l = c.language();
        Identifiers ids = c.identifiers().get();
        int idWidth = ids.longestSymbol();
        int valueWidth = digitsOf(l.symbols().size() - 1);

        List<BlockBinding.Row> rows = new ArrayList<>(l.symbols().size());
        for (int i = 0; i < l.symbols().size(); i++) {
            Symbol symbol = l.symbol(i);
            String id = ids.symbols().get(i);
            String description = SymbolDescriptions.of(symbol);
            rows.add(new BlockBinding.Row(symbol, new Vars()
                    .put("index", i).put("value", i).put("value.padded", padLeft(Integer.toString(i), valueWidth))
                    .put("id", id).put("id.padded", padRight(id, idWidth))
                    .put("kind", symbol.type().code())
                    .put("name", IdentifierGenerator.plainName(symbol))
                    .lazy("name.xml", () -> XmlText.encode(IdentifierGenerator.plainName(symbol)))
                    .lazy("name.java", () -> JavaEscape.apply(IdentifierGenerator.plainName(symbol)))
                    .put("description", description)
                    .lazy("description.xml", () -> XmlText.encode(description))
                    .lazy("description.java", () -> JavaEscape.apply(description))
                    .build()));
        }
        return rows;
    }

    // ---- rules ---------------------------------------------------------------------------------------

    private static Map<String, Supplier<String>> ruleTable(BlockBinding.Context c) {
        return new Vars().put("count", c.language().rules().size()).build();
    }

    private static List<BlockBinding.Row> ruleRows(BlockBinding.Context c) {
        Language l = c.language();
        Identifiers ids = c.identifiers().get();
        int idWidth = ids.longestRule();
        int valueWidth = digitsOf(l.rules().size() - 1);

        List<BlockBinding.Row> rows = new ArrayList<>(l.rules().size());
        for (int i = 0; i < l.rules().size(); i++) {
            Rule rule = l.rule(i);
            String id = ids.rules().get(i);
            String description = SymbolDescriptions.of(l, rule);
            rows.add(new BlockBinding.Row(rule, new Vars()
                    .put("index", i).put("value", i).put("value.padded", padLeft(Integer.toString(i), valueWidth))
                    .put("id", id).put("id.padded", padRight(id, idWidth))
                    .put("nonterminalindex", rule.symbolIndex())
                    .put("symbolcount", rule.subSymbolIndices().size())
                    .put("description", description)
                    .lazy("description.xml", () -> XmlText.encode(description))
                    .lazy("description.java", () -> JavaEscape.apply(description))
                    .build()));
        }
        return rows;
    }

    private static List<BlockBinding.Row> ruleSymbolRows(BlockBinding.Context c) {
        Rule rule = c.parent().nearest(Rule.class).orElseThrow();
        List<BlockBinding.Row> rows = new ArrayList<>();
        for (int symbolIndex : rule.subSymbolIndices()) {
            rows.add(new BlockBinding.Row(null, new Vars().put("symbolindex", symbolIndex).build()));
        }
        return rows;
    }

    // ---- character sets ------------------------------------------------------------------------------

    private static Map<String, Supplier<String>> charSetTable(BlockBinding.Context c) {
        return new Vars().put("count", c.language().charSets().size()).build();
    }

    private static List<BlockBinding.Row> charSetRows(BlockBinding.Context c) {
        List<BlockBinding.Row> rows = new ArrayList<>();
        String delimiter = c.settings().delimiter();
        String rangeChars = c.settings().rangeChars();
        for (int i = 0; i < c.language().charSets().size(); i++) {
            CharSet set = c.language().charSet(i);
            rows.add(new BlockBinding.Row(set, new Vars()
                    .put("index", i)
                    .put("charcount", set.size())
                    .lazy("chars.list", () -> String.join(delimiter + " ", numbers(set)))
                    .lazy("chars.rangelist", () -> String.join(delimiter + " ", ranges(set, rangeChars)))
                    .lazy("chars.xml", () -> xml(set))
                    .build()));
        }
        return rows;
    }

    private static List<BlockBinding.Row> charRows(BlockBinding.Context c) {
        CharSet set = c.parent().nearest(CharSet.class).orElseThrow();
        List<BlockBinding.Row> rows = new ArrayList<>(set.size());
        for (int codePoint : set.toCodePoints()) {
            rows.add(new BlockBinding.Row(null, new Vars().put("unicodeindex", codePoint).build()));
        }
        return rows;
    }

    private static List<String> numbers(CharSet set) {
        List<String> numbers = new ArrayList<>(set.size());
        for (int codePoint : set.toCodePoints()) {
            numbers.add(Integer.toString(codePoint));
        }
        return numbers;
    }

    /** Runs of consecutive characters become {@code first..last}; the rest stay single numbers. */
    private static List<String> ranges(CharSet set, String rangeChars) {
        List<String> parts = new ArrayList<>();
        for (CharSet.Range range : set.ranges()) {
            parts.add(range.start() == range.end()
                    ? Integer.toString(range.start())
                    : range.start() + rangeChars + range.end());
        }
        return parts;
    }

    private static String xml(CharSet set) {
        StringBuilder sb = new StringBuilder();
        for (int codePoint : set.toCodePoints()) {
            XmlText.append(sb, codePoint);
        }
        return sb.toString();
    }

    // ---- DFA -----------------------------------------------------------------------------------------

    private static Map<String, Supplier<String>> dfaTable(BlockBinding.Context c) {
        return new Vars().put("count", c.language().dfaStates().size())
                .put("initialstate", c.language().initialDfaState()).build();
    }

    private static List<BlockBinding.Row> dfaStateRows(BlockBinding.Context c) {
        List<BlockBinding.Row> rows = new ArrayList<>();
        for (int i = 0; i < c.language().dfaStates().size(); i++) {
            DfaState state = c.language().dfaState(i);
            rows.add(new BlockBinding.Row(state, new Vars()
                    .put("index", i)
                    .put("acceptindex", state.accept() ? state.acceptSymbolIndex() : -1)
                    .put("edgecount", state.edges().size())
                    .build()));
        }
        return rows;
    }

    private static List<BlockBinding.Row> dfaEdgeRows(BlockBinding.Context c) {
        DfaState state = c.parent().nearest(DfaState.class).orElseThrow();
        List<BlockBinding.Row> rows = new ArrayList<>();
        for (DfaEdge edge : state.edges()) {
            rows.add(new BlockBinding.Row(edge, new Vars()
                    .put("charsetindex", edge.charSetIndex())
                    .put("target", edge.targetStateIndex())
                    .build()));
        }
        return rows;
    }

    // ---- LALR ----------------------------------------------------------------------------------------

    private static Map<String, Supplier<String>> lalrTable(BlockBinding.Context c) {
        return new Vars().put("count", c.language().lalrStates().size())
                .put("initialstate", c.language().initialLalrState()).build();
    }

    private static List<BlockBinding.Row> lalrStateRows(BlockBinding.Context c) {
        List<BlockBinding.Row> rows = new ArrayList<>();
        for (int i = 0; i < c.language().lalrStates().size(); i++) {
            LalrState state = c.language().lalrState(i);
            rows.add(new BlockBinding.Row(state, new Vars()
                    .put("index", i)
                    .put("actioncount", state.actions().size())
                    .build()));
        }
        return rows;
    }

    private static List<BlockBinding.Row> lalrActionRows(BlockBinding.Context c) {
        LalrState state = c.parent().nearest(LalrState.class).orElseThrow();
        List<BlockBinding.Row> rows = new ArrayList<>();
        for (LalrAction action : state.actions()) {
            rows.add(new BlockBinding.Row(action, new Vars()
                    .put("action", action.type().code())
                    .put("action.name", actionName(action))
                    .put("symbolindex", action.symbolId())
                    .put("value", action.target())
                    .build()));
        }
        return rows;
    }

    /** The names from the format's "Action Details" table. */
    private static String actionName(LalrAction action) {
        return switch (action.type()) {
            case SHIFT -> "Shift";
            case REDUCE -> "Reduce Rule";
            case GOTO -> "Goto";
            case ACCEPT -> "Accept";
        };
    }
}
