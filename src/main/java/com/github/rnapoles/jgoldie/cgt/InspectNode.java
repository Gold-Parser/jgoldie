package com.github.rnapoles.jgoldie.cgt;

import java.util.ArrayList;
import java.util.List;

/** A labelled tree node, drawn with box-drawing characters or plain ASCII. */
final class InspectNode {
    final String label;
    final List<InspectNode> children = new ArrayList<>();

    InspectNode(String label) {
        this.label = label;
    }

    InspectNode add(String childLabel) {
        InspectNode child = new InspectNode(childLabel);
        children.add(child);
        return child;
    }

    InspectNode add(InspectNode child) {
        children.add(child);
        return child;
    }

    String render(boolean ascii) {
        StringBuilder sb = new StringBuilder();
        sb.append(label).append('\n');
        draw(this, "", ascii, sb);
        String text = sb.toString();
        return ascii ? text.replace("→", "->").replace("↔", "<->").replace("…", "...") : text;
    }

    private static void draw(InspectNode node, String prefix, boolean ascii, StringBuilder sb) {
        String tee = ascii ? "|- " : "├─ ";
        String end = ascii ? "`- " : "└─ ";
        String bar = ascii ? "|  " : "│  ";
        for (int i = 0; i < node.children.size(); i++) {
            boolean last = i == node.children.size() - 1;
            InspectNode child = node.children.get(i);
            sb.append(prefix).append(last ? end : tee).append(child.label).append('\n');
            draw(child, prefix + (last ? "   " : bar), ascii, sb);
        }
    }
}
