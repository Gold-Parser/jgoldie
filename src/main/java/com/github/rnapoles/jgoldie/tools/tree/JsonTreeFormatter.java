package com.github.rnapoles.jgoldie.tools.tree;

import java.util.Map;

/** Writes a tree as JSON: {@code {"name": ..., "attributes": {...}, "children": [...]}}. */
public final class JsonTreeFormatter implements TreeFormatter {
    private final boolean pretty;

    public JsonTreeFormatter(boolean pretty) {
        this.pretty = pretty;
    }

    @Override
    public String format(TreeNode root) {
        StringBuilder sb = new StringBuilder();
        write(sb, root, 0);
        if (pretty) {
            sb.append('\n');
        }
        return sb.toString();
    }

    private void write(StringBuilder sb, TreeNode node, int depth) {
        sb.append('{');
        newline(sb, depth + 1);
        sb.append("\"name\":").append(space()).append(quote(node.name()));

        if (!node.attributes().isEmpty()) {
            sb.append(',');
            newline(sb, depth + 1);
            sb.append("\"attributes\":").append(space()).append('{');
            boolean first = true;
            for (Map.Entry<String, Object> entry : node.attributeEntries()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                newline(sb, depth + 2);
                sb.append(quote(entry.getKey())).append(':').append(space()).append(value(entry.getValue()));
            }
            newline(sb, depth + 1);
            sb.append('}');
        }
        if (!node.children().isEmpty()) {
            sb.append(',');
            newline(sb, depth + 1);
            sb.append("\"children\":").append(space()).append('[');
            boolean first = true;
            for (TreeNode child : node.children()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                newline(sb, depth + 2);
                write(sb, child, depth + 2);
            }
            newline(sb, depth + 1);
            sb.append(']');
        }
        newline(sb, depth);
        sb.append('}');
    }

    private void newline(StringBuilder sb, int depth) {
        if (pretty) {
            sb.append('\n').append("  ".repeat(depth));
        }
    }

    private String space() {
        return pretty ? " " : "";
    }

    private static String value(Object value) {
        return value instanceof Number || value instanceof Boolean ? value.toString() : quote(String.valueOf(value));
    }

    static String quote(String text) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
