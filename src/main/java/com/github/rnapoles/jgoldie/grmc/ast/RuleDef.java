package com.github.rnapoles.jgoldie.grmc.ast;

import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.List;

/** One right-hand side of a rule; the left-hand side is the enclosing {@link NonTerminalDef}. */
public final class RuleDef {

    /** A symbol on the right-hand side. */
    public record SymbolRef(String name, boolean nonTerminal, Token location) {}

    private final List<SymbolRef> symbols = new ArrayList<>();
    private final int sourceOrder;
    private Token location;

    /** @param sourceOrder position of this rule among all rules in the grammar file (first is 0) */
    public RuleDef(int sourceOrder) {
        this.sourceOrder = sourceOrder;
    }

    public List<SymbolRef> symbols() {
        return symbols;
    }

    /** The text of this alternative in the grammar source, for messages about the rule; may be null. */
    public Token location() {
        return location;
    }

    public void setLocation(Token location) {
        this.location = location;
    }

    public int sourceOrder() {
        return sourceOrder;
    }
}
