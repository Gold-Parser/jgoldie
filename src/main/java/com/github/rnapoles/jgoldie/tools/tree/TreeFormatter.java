package com.github.rnapoles.jgoldie.tools.tree;

/** Serialises a {@link TreeNode} to text (Strategy). */
public interface TreeFormatter {
    String format(TreeNode root);

    static TreeFormatter of(String type, boolean pretty) {
        return switch (type) {
            case "json" -> new JsonTreeFormatter(pretty);
            case "xml" -> new XmlTreeFormatter(pretty);
            default -> throw new IllegalArgumentException("Unknown output type: " + type);
        };
    }
}
