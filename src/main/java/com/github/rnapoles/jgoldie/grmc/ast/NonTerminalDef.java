package com.github.rnapoles.jgoldie.grmc.ast;

import java.util.ArrayList;
import java.util.List;

/** A non-terminal and all of its alternatives. */
public final class NonTerminalDef {
    private final List<RuleDef> rules = new ArrayList<>();
    private int id = -7; // easily recognisable "not yet assigned"

    public List<RuleDef> rules() { return rules; }
    public int id() { return id; }
    public void id(int id) { this.id = id; }
}
