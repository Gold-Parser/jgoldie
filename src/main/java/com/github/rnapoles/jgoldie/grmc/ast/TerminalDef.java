package com.github.rnapoles.jgoldie.grmc.ast;

import com.github.rnapoles.jgoldie.model.SymbolType;

/** A terminal as defined by the grammar (explicitly, or implicitly by a literal inside a rule). */
public final class TerminalDef {
    private final boolean explicit;
    private final SymbolType type;
    private final RegexAst regex;
    private com.github.rnapoles.jgoldie.token.Token location;
    private int id = -7; // easily recognisable "not yet assigned"

    public TerminalDef(boolean explicit, SymbolType type, RegexAst regex) {
        this.explicit = explicit;
        this.type = type;
        this.regex = regex;
    }

    /** Was it declared with its own definition (as opposed to appearing as a literal in a rule)? */
    public boolean explicit() { return explicit; }
    public SymbolType type() { return type; }
    /** Null only for the built-in EOF and Error terminals. */
    public RegexAst regex() { return regex; }
    /**
     * A "Virtual Terminals" entry: it is in the symbol table but has no pattern, so the lexer never produces it;
     * the program creates such tokens itself (an indent or dedent, say).
     */
    public boolean isVirtual() { return type == SymbolType.TERMINAL && regex == null; }
    /** Where it is defined (or first used as a literal) in the grammar, for error messages; null if unknown. */
    public com.github.rnapoles.jgoldie.token.Token location() { return location; }
    public TerminalDef at(com.github.rnapoles.jgoldie.token.Token where) {
        this.location = where;
        return this;
    }
    public int id() { return id; }
    public void id(int id) { this.id = id; }

    /**
     * Terminals that cannot repeat unboundedly win when two terminals match the same text
     * (so a keyword beats an identifier).
     */
    public int priority() {
        return regex != null && regex.hasKleeneMany() ? 0 : 1;
    }

    public TerminalDef withType(SymbolType newType) {
        TerminalDef copy = new TerminalDef(explicit, newType, regex);
        copy.id = id;
        copy.location = location;
        return copy;
    }

    public TerminalDef withRegex(RegexAst newRegex) {
        TerminalDef copy = new TerminalDef(explicit, type, newRegex);
        copy.id = id;
        copy.location = location;
        return copy;
    }
}
