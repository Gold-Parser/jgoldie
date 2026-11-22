package com.github.rnapoles.jgoldie.tools.tree;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A generic labelled tree used for serialising parse trees and token lists (Composite pattern). */
public final class TreeNode {
    private final String name;
    private final Map<String, Object> attributes = new LinkedHashMap<>();
    private final List<TreeNode> children = new ArrayList<>();

    public TreeNode(String name) {
        this.name = name;
    }

    public TreeNode attribute(String key, Object value) {
        attributes.put(key, value);
        return this;
    }

    public TreeNode child(TreeNode child) {
        children.add(child);
        return this;
    }

    public String name() { return name; }
    public Map<String, Object> attributes() { return Collections.unmodifiableMap(attributes); }
    public List<TreeNode> children() { return Collections.unmodifiableList(children); }

    /** Attributes in insertion order (for formatters). */
    Iterable<Map.Entry<String, Object>> attributeEntries() {
        return attributes.entrySet();
    }

    public String format(TreeFormatter formatter) {
        return formatter.format(this);
    }
}
