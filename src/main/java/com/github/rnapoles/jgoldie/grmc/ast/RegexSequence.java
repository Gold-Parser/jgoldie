package com.github.rnapoles.jgoldie.grmc.ast;

import java.util.List;

/** Items that must match one after another. */
public record RegexSequence(List<RegexItem> items) {
    public RegexSequence {
        items = List.copyOf(items);
    }

    public boolean hasKleeneMany() {
        return items.stream().anyMatch(RegexItem::hasKleeneMany);
    }
}
