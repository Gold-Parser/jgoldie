package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.grmc.nfa.NfaEdge;
import com.github.rnapoles.jgoldie.grmc.nfa.NfaState;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntFunction;

/** Renders the lexer's NFA or DFA as a Graphviz DOT graph, for debugging grammars. */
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
        return render(nodes);
    }

    /**
     * @param symbolName names a terminal by its symbol-table index, for the accepting states
     */
    public static String dfa(List<DfaState> states, List<CharSet> charSets, IntFunction<String> symbolName) {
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
        return render(nodes);
    }

    private static String render(List<Node> nodes) {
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
