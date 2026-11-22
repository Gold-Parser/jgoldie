package com.github.rnapoles.jgoldie.tools.tree;

import java.util.Map;

/** Writes a tree as XML: {@code <node name="..." attr="...">children</node>}. */
public final class XmlTreeFormatter implements TreeFormatter {
    private final boolean pretty;

    public XmlTreeFormatter(boolean pretty) {
        this.pretty = pretty;
    }

    @Override
    public String format(TreeNode root) {
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        if (pretty) {
            sb.append('\n');
        }
        write(sb, root, 0);
        if (pretty) {
            sb.append('\n');
        }
        return sb.toString();
    }

    private void write(StringBuilder sb, TreeNode node, int depth) {
        indent(sb, depth);
        sb.append("<node name=\"").append(escape(node.name())).append('"');
        for (Map.Entry<String, Object> entry : node.attributeEntries()) {
            sb.append(' ').append(entry.getKey()).append("=\"").append(escape(String.valueOf(entry.getValue()))).append('"');
        }
        if (node.children().isEmpty()) {
            sb.append("/>");
            return;
        }
        sb.append('>');
        for (TreeNode child : node.children()) {
            if (pretty) {
                sb.append('\n');
            }
            write(sb, child, depth + 1);
        }
        if (pretty) {
            sb.append('\n');
        }
        indent(sb, depth);
        sb.append("</node>");
    }

    private void indent(StringBuilder sb, int depth) {
        if (pretty) {
            sb.append("  ".repeat(depth));
        }
    }

    private static String escape(String text) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\n' -> sb.append("&#10;");
                case '\r' -> sb.append("&#13;");
                case '\t' -> sb.append("&#9;");
                default -> {
                    if (c < 0x20) {
                        sb.append(' '); // control characters are not legal in XML 1.0
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}
