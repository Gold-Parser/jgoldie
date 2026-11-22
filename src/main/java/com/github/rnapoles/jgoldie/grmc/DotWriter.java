package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.grmc.nfa.NfaEdge;
import com.github.rnapoles.jgoldie.grmc.nfa.NfaState;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.LalrState;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntFunction;

/** Renders the lexer's NFA or DFA, the LALR state graph, or a parse tree as a Graphviz DOT graph, for debugging grammars. */
public final class DotWriter {

    /** The parts of a state the diagram needs. */
    private record Node(int id, int acceptSymbolId, String acceptName, List<Arrow> arrows) {
        String label() {
            StringBuilder sb = new StringBuilder("\"S_").append(id);
            if (acceptSymbolId != -1) {
                sb.append(": ");
                if (acceptSymbolId >= 0 && !acceptName.isEmpty()) {
                    sb.append(acceptName);
                } else {
                    sb.append('#').append(acceptSymbolId);
                }
            }
            return sb.append('"').toString();
        }
    }

    /** One transition: on nothing, on named sets, or on specific characters. */
    private record Arrow(int target, boolean epsilon, String charSetName, int[] characters) {}

    private DotWriter() {}

    public static String nfa(List<NfaState> states) {
        List<Node> nodes = new ArrayList<>();
        for (NfaState state : states) {
            List<Arrow> arrows = new ArrayList<>();
            for (NfaEdge edge : state.edges()) {
                boolean named = !edge.charSetName().isEmpty()
                        && edge.charSetName().charAt(0) != '&' && edge.charSetName().charAt(0) != '#';
                arrows.add(new Arrow(edge.target().id(), edge.isEpsilon(), named ? edge.charSetName() : "",
                        edge.isEpsilon() || named ? new int[0] : new int[] {edge.input()}));
            }
            nodes.add(new Node(state.id(), state.acceptSymbolId(), state.acceptSymbolName(), arrows));
        }
        return render(nodes, -1);
    }

    /**
     * @param symbolName names a terminal by its symbol-table index, for the accepting states
     */
    public static String dfa(List<DfaState> states, List<CharSet> charSets, IntFunction<String> symbolName) {
        return dfa(states, charSets, symbolName, -1);
    }

    /** As above; {@code initialState} (or -1 for none) gets an arrow coming from nowhere, to show where lexing starts. */
    public static String dfa(List<DfaState> states, List<CharSet> charSets, IntFunction<String> symbolName,
                             int initialState) {
        List<Node> nodes = new ArrayList<>();
        for (int i = 0; i < states.size(); i++) {
            DfaState state = states.get(i);
            List<Arrow> arrows = new ArrayList<>();
            for (DfaEdge edge : state.edges()) {
                arrows.add(new Arrow(edge.targetStateIndex(), false, "",
                        charSets.get(edge.charSetIndex()).toCodePoints()));
            }
            int accept = state.accept() ? state.acceptSymbolIndex() : -1;
            nodes.add(new Node(i, accept, accept == -1 ? "" : symbolName.apply(accept), arrows));
        }
        return render(nodes, initialState);
    }

    private static String render(List<Node> nodes, int initialState) {
        StringBuilder dot = new StringBuilder("digraph fsm {\n");
        dot.append("\trankdir=LR;\n");
        dot.append("\tedge [ fontname=\"monospace\" fontsize=16 ];\n");

        StringBuilder accepting = new StringBuilder();
        for (Node node : nodes) {
            if (node.acceptSymbolId() != -1) {
                accepting.append(node.label()).append(' ');
            }
        }
        if (accepting.length() > 0) {
            dot.append("\tnode [ fontname=\"monospace\" fontsize=14 shape=doubleoctagon ];\n");
            dot.append('\t').append(accepting).append(";\n");
        }
        dot.append("\tnode [ fontname=\"monospace\" fontsize=14 shape=circle ];\n");

        if (initialState >= 0 && initialState < nodes.size()) {
            dot.append("\t__start [ shape=point label=\"\" ];\n");
            dot.append("\t__start -> %s;%n".formatted(nodes.get(initialState).label()));
        }
        for (Node node : nodes) {
            appendEdges(dot, nodes, node);
        }
        return dot.append("}\n").toString();
    }

    private static void appendEdges(StringBuilder dot, List<Node> nodes, Node node) {
        TreeMap<Integer, Set<String>> setNames = new TreeMap<>();
        TreeMap<Integer, List<Integer>> characters = new TreeMap<>();

        for (Arrow arrow : node.arrows()) {
            if (arrow.epsilon()) {
                dot.append("\t%s -> %s [ style=dashed color=red ];%n".formatted(
                        node.label(), nodes.get(arrow.target()).label()));
            } else if (!arrow.charSetName().isEmpty()) {
                setNames.computeIfAbsent(arrow.target(), k -> new LinkedHashSet<>()).add(arrow.charSetName());
            } else {
                List<Integer> list = characters.computeIfAbsent(arrow.target(), k -> new ArrayList<>());
                for (int ch : arrow.characters()) {
                    list.add(ch);
                }
            }
        }

        TreeMap<Integer, StringBuilder> labels = new TreeMap<>();
        setNames.forEach((target, names) -> {
            StringBuilder label = labels.computeIfAbsent(target, k -> new StringBuilder());
            names.forEach(name -> label.append('{').append(name).append('}'));
        });
        characters.forEach((target, chars) -> {
            StringBuilder label = labels.computeIfAbsent(target, k -> new StringBuilder());
            for (int[] range : toRanges(chars)) {
                if (range[0] == range[1]) {
                    label.append(labelOf(range[0], true));
                } else {
                    label.append('[').append(labelOf(range[0], false)).append('-')
                            .append(labelOf(range[1], false)).append(']');
                }
            }
        });
        labels.forEach((target, label) -> dot.append("\t%s -> %s [ label=\"%s\" ];%n".formatted(
                node.label(), nodes.get(target).label(), label)));
    }


    // ---- LALR state graph ----------------------------------------------------------------------

    private static final int MAX_LOOKAHEADS = 8;

    /**
     * The LALR automaton: one circle per state, shift (solid) and goto (dashed) edges labelled with the symbol, and
     * a box per rule that is reduced, reached by an edge labelled with the lookahead terminals. The accepting
     * action leads to an {@code ACCEPT} node.
     */
    public static String lalr(Language language) {
        StringBuilder dot = new StringBuilder("digraph lalr {\n");
        dot.append("\trankdir=LR;\n");
        dot.append("\tedge [ fontname=\"monospace\" fontsize=14 ];\n");
        dot.append("\tnode [ fontname=\"monospace\" fontsize=14 shape=circle ];\n");

        List<LalrState> states = language.lalrStates();
        dot.append("\t__start [ shape=point label=\"\" ];\n");
        dot.append("\t__start -> S_%d;%n".formatted(language.initialLalrState()));

        boolean accept = false;
        Map<Integer, Boolean> reduced = new LinkedHashMap<>();
        StringBuilder edges = new StringBuilder();
        for (int i = 0; i < states.size(); i++) {
            Map<String, List<String>> byEdge = new LinkedHashMap<>();
            Map<Integer, List<String>> reduces = new LinkedHashMap<>();
            for (LalrAction action : states.get(i).actions()) {
                String symbol = language.symbol(action.symbolId()).name();
                switch (action.type()) {
                    case SHIFT -> byEdge.computeIfAbsent("S_%d|solid".formatted(action.target()),
                            k -> new ArrayList<>()).add(symbol);
                    case GOTO -> byEdge.computeIfAbsent("S_%d|dashed".formatted(action.target()),
                            k -> new ArrayList<>()).add(symbol);
                    case REDUCE -> reduces.computeIfAbsent(action.target(), k -> new ArrayList<>()).add(symbol);
                    case ACCEPT -> {
                        byEdge.computeIfAbsent("ACCEPT|bold", k -> new ArrayList<>()).add(symbol);
                    }
                }
            }
            for (Map.Entry<String, List<String>> e : byEdge.entrySet()) {
                String[] parts = e.getKey().split("\\|");
                accept |= parts[0].equals("ACCEPT");
                edges.append("\tS_%d -> %s [ style=%s label=\"%s\" ];%n".formatted(
                        i, parts[0], parts[1], escape(joinLimited(e.getValue()))));
            }
            for (Map.Entry<Integer, List<String>> e : reduces.entrySet()) {
                reduced.put(e.getKey(), true);
                edges.append("\tS_%d -> R_%d [ color=red label=\"%s\" ];%n".formatted(
                        i, e.getKey(), escape(joinLimited(e.getValue()))));
            }
        }
        if (accept) {
            dot.append("\tACCEPT [ shape=doublecircle ];\n");
        }
        for (int rule : reduced.keySet()) {
            dot.append("\tR_%d [ shape=box color=red label=\"R%d: %s\" ];%n".formatted(
                    rule, rule, escape(language.ruleToString(rule))));
        }
        return dot.append(edges).append("}\n").toString();
    }

    private static String joinLimited(List<String> names) {
        if (names.size() <= MAX_LOOKAHEADS) {
            return String.join(" ", names);
        }
        return String.join(" ", names.subList(0, MAX_LOOKAHEADS)) + " ... (+" + (names.size() - MAX_LOOKAHEADS) + ")";
    }

    // ---- parse tree ----------------------------------------------------------------------------

    /** A parse tree: ellipses for non-terminals (labelled with their rule), boxes with the text for terminals. */
    public static String parseTree(Language language, Token root) {
        StringBuilder dot = new StringBuilder("digraph parsetree {\n");
        dot.append("\tnode [ fontname=\"monospace\" fontsize=14 ];\n");
        dot.append("\tedge [ arrowhead=none ];\n");
        int[] counter = {0};
        appendTree(dot, language, root, counter);
        return dot.append("}\n").toString();
    }

    private static int appendTree(StringBuilder dot, Language language, Token token, int[] counter) {
        int id = counter[0]++;
        if (token.type() == SymbolType.NON_TERMINAL) {
            String label = escape(token.name());
            if (token.ruleId() >= 0) {
                label += "\\n" + escape(language.ruleToString(token.ruleId()));
            }
            dot.append("\tN_%d [ shape=ellipse label=\"%s\" ];%n".formatted(id, label));
            for (Token child : token.children()) {
                int childId = appendTree(dot, language, child, counter);
                dot.append("\tN_%d -> N_%d;%n".formatted(id, childId));
            }
        } else {
            Symbol symbol = token.symbol();
            dot.append("\tN_%d [ shape=box style=filled fillcolor=lightgrey label=\"%s\\n%s\" ];%n".formatted(
                    id, escape(symbol.name()), escape(token.toString(com.github.rnapoles.jgoldie.token.TokenToStringMode.FULL))));
        }
        return id;
    }

    /** Escapes text for use inside a quoted DOT label. */
    private static String escape(String text) {
        StringBuilder sb = new StringBuilder();
        text.codePoints().forEach(cp -> {
            switch (cp) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\\\n");
                case '\r' -> sb.append("\\\\r");
                case '\t' -> sb.append("\\\\t");
                default -> sb.appendCodePoint(Character.isISOControl(cp) ? '?' : cp);
            }
        });
        return sb.toString();
    }

    // ---- character ranges and labels -----------------------------------------------------------

    private static boolean isUpper(int ch) { return ch >= 'A' && ch <= 'Z'; }
    private static boolean isLower(int ch) { return ch >= 'a' && ch <= 'z'; }
    private static boolean isDigit(int ch) { return ch >= '0' && ch <= '9'; }
    private static boolean isPunct(int ch) { return "~!@#$%^*()_-+=\\:;'<>.,?/".indexOf(ch) >= 0; }
    private static boolean isNamedPunct(int ch) { return " \t\r\n\u000B\f{}&[]|`\"\u00A0".indexOf(ch) >= 0; }

    /** Should a new range start between two consecutive characters of a label? */
    private static boolean splitBetween(int previous, int ch) {
        return ch > previous + 1
                || isUpper(ch) != isUpper(previous)
                || isLower(ch) != isLower(previous)
                || isDigit(ch) != isDigit(previous)
                || isPunct(ch) || isPunct(previous)
                || isNamedPunct(ch) || isNamedPunct(previous);
    }

    private static List<int[]> toRanges(List<Integer> characters) {
        int[] sorted = characters.stream().mapToInt(Integer::intValue).distinct().sorted().toArray();
        List<int[]> ranges = new ArrayList<>();
        int i = 0;
        while (i < sorted.length) {
            int first = sorted[i];
            int last = first;
            while (i + 1 < sorted.length && !splitBetween(last, sorted[i + 1])) {
                last = sorted[++i];
            }
            ranges.add(new int[] {first, last});
            i++;
        }
        return ranges;
    }

    private static String labelOfCode(int code) {
        return switch (code) {
            case '[' -> "LSqBracket";
            case ']' -> "RSqBracket";
            case '{' -> "LCurly";
            case '}' -> "RCurly";
            case '|' -> "Pipe";
            case '"' -> "DblQuot";
            case '`' -> "BackTick";
            case '&' -> "Amp";
            case ' ' -> "Sp";
            case '\t' -> "Tab";
            case '\r' -> "CR";
            case '\n' -> "NL";
            case 0x0B -> "VT";
            case '\f' -> "FF";
            case 0xA0 -> "NBSP";
            default -> "%Xh".formatted(code);
        };
    }

    private static String labelOf(int code, boolean bracketEscapes) {
        if (isUpper(code) || isLower(code) || isDigit(code) || isPunct(code)) {
            return new String(Character.toChars(code));
        }
        String name = labelOfCode(code);
        return bracketEscapes ? "[" + name + "]" : name;
    }
}
