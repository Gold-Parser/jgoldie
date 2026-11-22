package com.github.rnapoles.jgoldie.model;

import java.util.Objects;

/** One entry of an LALR state: "on {@code symbolId}, do {@code type} with {@code target}". */
public record LalrAction(int symbolId, LalrActionType type, int target) {
    public LalrAction {
        Objects.requireNonNull(type, "type");
    }
}
