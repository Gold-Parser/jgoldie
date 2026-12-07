package com.github.rnapoles.jgoldie.template.pgt;

import java.util.List;

/** An element of a parsed template (Composite: blocks contain further nodes). */
public sealed interface TemplateNode {

    /** A line of output text, possibly containing {@code %Variable%} references. */
    record Text(String content, boolean terminated, int line) implements TemplateNode {}

    /** A tag such as {@code ##DELIMITER ','} that changes the settings for what follows it. */
    record Setting(SettingType type, String value, int line) implements TemplateNode {}

    /**
     * A {@code ##X ... ##END-X} block. Settings written inside the block apply to the whole block (and the
     * blocks inside it) and are kept apart from the body, because they produce no output.
     */
    record Block(BlockType type, List<Setting> settings, List<TemplateNode> body, int line) implements TemplateNode {
        public Block {
            settings = List.copyOf(settings);
            body = List.copyOf(body);
        }
    }
}
