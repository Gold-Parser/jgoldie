package com.github.rnapoles.jgoldie.grmc.ast;

import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.SymbolType;

/**
 * Everything a {@code .grm} file defines, in a form the later compiler stages can work from
 * (this is the "AST" of the grammar compiler).
 */
public final class GrammarModel {
    public static final String WHITESPACE = "Whitespace";

    private String name;
    private String version;
    private String author;
    private String about;
    private boolean caseSensitive;
    private boolean useAnsiMapping = true;
    private boolean usingDefaultWhitespace = true;
    private boolean autoWhitespace = true;
    private String startSymbol;
    private int nextRuleOrder;

    private final NameTable<String> otherParameters = new NameTable<>();
    private final NameTable<CharSet> charSets = BuiltinCharSets.createTable();
    private final NameTable<TerminalDef> terminals = new NameTable<>();
    private final NameTable<NonTerminalDef> nonTerminals = new NameTable<>();

    public GrammarModel() {
        terminals.put("EOF", new TerminalDef(true, SymbolType.EOF, null));
        terminals.put("Error", new TerminalDef(true, SymbolType.ERROR, null));
        terminals.put(WHITESPACE, new TerminalDef(true, SymbolType.WHITESPACE, null));
    }

    public String name() { return name; }
    public String version() { return version; }
    public String author() { return author; }
    public String about() { return about; }
    public boolean caseSensitive() { return caseSensitive; }
    /** "Character Mapping" = Windows-1252/ANSI (the default) rather than Unicode. */
    public boolean useAnsiMapping() { return useAnsiMapping; }
    public boolean usingDefaultWhitespace() { return usingDefaultWhitespace; }
    /** "Auto Whitespace" (default true): create a Whitespace terminal when the grammar does not define one. */
    public boolean autoWhitespace() { return autoWhitespace; }
    /** The "Start Symbol" parameter without angle brackets, or null if none was given. */
    public String startSymbol() { return startSymbol; }

    public void name(String v) { name = v; }
    public void version(String v) { version = v; }
    public void author(String v) { author = v; }
    public void about(String v) { about = v; }
    public void caseSensitive(boolean v) { caseSensitive = v; }
    public void useAnsiMapping(boolean v) { useAnsiMapping = v; }
    public void usingDefaultWhitespace(boolean v) { usingDefaultWhitespace = v; }
    public void autoWhitespace(boolean v) { autoWhitespace = v; }
    public void startSymbol(String v) { startSymbol = v; }

    /** Hands out consecutive numbers to rules as they are encountered in the file. */
    public int nextRuleOrder() { return nextRuleOrder++; }
    public int ruleCount() { return nextRuleOrder; }

    public NameTable<String> otherParameters() { return otherParameters; }
    public NameTable<CharSet> charSets() { return charSets; }
    public NameTable<TerminalDef> terminals() { return terminals; }
    public NameTable<NonTerminalDef> nonTerminals() { return nonTerminals; }
}
