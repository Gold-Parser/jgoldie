package com.github.rnapoles.jgoldie.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.ConcurrentHashMap;

/**
 * An immutable, fully-compiled GOLD language: metadata plus the symbol, character-set,
 * rule, DFA (lexer) and LALR (parser) tables. Create instances with {@link Builder}.
 * Instances are safe to share between threads.
 */
public final class Language {
    private final String name;
    private final String version;
    private final String author;
    private final String about;
    private final boolean caseSensitive;
    private final String filename;

    private final List<Symbol> symbols;
    private final List<CharSet> charSets;
    private final List<Rule> rules;
    private final List<DfaState> dfaStates;
    private final List<LalrState> lalrStates;

    private final int startSymbolIndex;
    private final int initialDfaState;
    private final int initialLalrState;
    private final int eofSymbolIndex;
    private final int errorSymbolIndex;

    private final Map<String, List<Symbol>> symbolsByName;
    private final Map<List<String>, Integer> ruleIdCache = new ConcurrentHashMap<>();

    private Language(Builder b) {
        this.name = b.name;
        this.version = b.version;
        this.author = b.author;
        this.about = b.about;
        this.caseSensitive = b.caseSensitive;
        this.filename = b.filename;
        this.symbols = List.copyOf(b.symbols);
        this.charSets = List.copyOf(b.charSets);
        this.rules = List.copyOf(b.rules);
        this.dfaStates = List.copyOf(b.dfaStates);
        this.lalrStates = List.copyOf(b.lalrStates);
        this.startSymbolIndex = b.startSymbolIndex;
        this.initialDfaState = b.initialDfaState;
        this.initialLalrState = b.initialLalrState;
        this.eofSymbolIndex = b.eofSymbolIndex >= 0 ? b.eofSymbolIndex : lastIndexOfType(SymbolType.EOF);
        this.errorSymbolIndex = b.errorSymbolIndex >= 0 ? b.errorSymbolIndex : lastIndexOfType(SymbolType.ERROR);

        Map<String, List<Symbol>> lookup = new LinkedHashMap<>();
        for (Symbol symbol : symbols) {
            lookup.computeIfAbsent(symbol.name(), k -> new ArrayList<>()).add(symbol);
        }
        lookup.replaceAll((k, v) -> List.copyOf(v));
        this.symbolsByName = Collections.unmodifiableMap(lookup);
    }

    private int lastIndexOfType(SymbolType type) {
        for (int i = symbols.size() - 1; i >= 0; i--) {
            if (symbols.get(i).type() == type) {
                return i;
            }
        }
        throw new IllegalStateException("Language has no " + type.displayName() + " symbol");
    }

    // ---- metadata ----------------------------------------------------------------------------

    public String name() { return name; }
    public String version() { return version; }
    public String author() { return author; }
    public String about() { return about; }
    public boolean caseSensitive() { return caseSensitive; }
    /** The file this language was loaded from, or an empty string. */
    public String filename() { return filename; }

    // ---- tables ------------------------------------------------------------------------------

    public List<Symbol> symbols() { return symbols; }
    public List<CharSet> charSets() { return charSets; }
    public List<Rule> rules() { return rules; }
    public List<DfaState> dfaStates() { return dfaStates; }
    public List<LalrState> lalrStates() { return lalrStates; }

    public Symbol symbol(int index) { return symbols.get(index); }

    /**
     * The terminals that the lexer can never produce because no DFA state accepts them ("Virtual Terminals"):
     * the program creates such tokens itself, e.g. for the indentation of a Python-like language.
     */
    public List<Symbol> virtualTerminals() {
        java.util.Set<Integer> accepted = new java.util.HashSet<>();
        for (DfaState state : dfaStates) {
            if (state.accept()) {
                accepted.add(state.acceptSymbolIndex());
            }
        }
        return symbols.stream()
                .filter(s -> s.type() == SymbolType.TERMINAL && !accepted.contains(s.id())).toList();
    }
    public CharSet charSet(int index) { return charSets.get(index); }
    public Rule rule(int index) { return rules.get(index); }
    public DfaState dfaState(int index) { return dfaStates.get(index); }
    public LalrState lalrState(int index) { return lalrStates.get(index); }

    public int startSymbolIndex() { return startSymbolIndex; }
    public int initialDfaState() { return initialDfaState; }
    public int initialLalrState() { return initialLalrState; }
    public int eofSymbolIndex() { return eofSymbolIndex; }
    public int errorSymbolIndex() { return errorSymbolIndex; }

    public Symbol startSymbol() { return symbols.get(startSymbolIndex); }
    public Symbol eofSymbol() { return symbols.get(eofSymbolIndex); }
    public Symbol errorSymbol() { return symbols.get(errorSymbolIndex); }

    // ---- symbol lookup -----------------------------------------------------------------------

    /** All symbols with the given name (more than one if the name is ambiguous across types). */
    public List<Symbol> symbolsNamed(String symbolName) {
        return symbolsByName.getOrDefault(symbolName, List.of());
    }

    public boolean isSymbolNameValid(String symbolName) {
        return !symbolsNamed(symbolName).isEmpty();
    }

    public boolean isSymbolNameAmbiguous(String symbolName) {
        return symbolsNamed(symbolName).size() > 1;
    }

    public Set<String> uniqueSymbolNames() {
        return symbolsByName.keySet();
    }

    /** Comma-separated display names of the types a (possibly ambiguous) symbol name can have. */
    public String symbolTypesOf(String symbolName) {
        StringJoiner joiner = new StringJoiner(", ");
        symbolsNamed(symbolName).forEach(s -> joiner.add(s.type().displayName()));
        return joiner.toString();
    }

    // ---- rule lookup -------------------------------------------------------------------------

    /**
     * Finds the id of the rule {@code parentSymbol ::= subSymbols...}. For an empty rule pass no sub-symbols.
     *
     * @throws IllegalArgumentException if a name is unknown or ambiguous, or the rule does not exist
     */
    public int ruleIdOf(String parentSymbol, String... subSymbols) {
        List<String> key = new ArrayList<>(subSymbols.length + 1);
        key.add(parentSymbol);
        key.addAll(Arrays.asList(subSymbols));
        Integer cached = ruleIdCache.get(key);
        if (cached != null) {
            return cached;
        }
        int ruleId = findRuleId(parentSymbol, subSymbols);
        ruleIdCache.put(key, ruleId);
        return ruleId;
    }

    private int findRuleId(String parentSymbol, String[] subSymbols) {
        int parentId = unambiguousSymbolId(parentSymbol, parentSymbol, subSymbols);
        int[] subIds = new int[subSymbols.length];
        for (int i = 0; i < subSymbols.length; i++) {
            subIds[i] = unambiguousSymbolId(subSymbols[i], parentSymbol, subSymbols);
        }
        for (int ruleId = 0; ruleId < rules.size(); ruleId++) {
            Rule rule = rules.get(ruleId);
            if (rule.symbolIndex() == parentId && rule.subSymbolIndices().equals(toList(subIds))) {
                return ruleId;
            }
        }
        throw noSuchRule(parentSymbol, subSymbols);
    }

    private static List<Integer> toList(int[] ids) {
        List<Integer> list = new ArrayList<>(ids.length);
        for (int id : ids) {
            list.add(id);
        }
        return list;
    }

    private int unambiguousSymbolId(String symbolName, String parentSymbol, String[] subSymbols) {
        if (isSymbolNameAmbiguous(symbolName)) {
            throw new IllegalArgumentException(
                    "Symbol '%s' is ambiguous, it could be any of the following types: %s%n"
                            + "Goldie does not yet support disambiguation of symbol names at runtime."
                                    .formatted(symbolName, symbolTypesOf(symbolName)));
        }
        if (!isSymbolNameValid(symbolName)) {
            throw noSuchRule(parentSymbol, subSymbols);
        }
        return symbolsNamed(symbolName).get(0).id();
    }

    private static IllegalArgumentException noSuchRule(String parentSymbol, String[] subSymbols) {
        return new IllegalArgumentException(
                "Rule does not exist: %s ::= %s".formatted(parentSymbol, Arrays.toString(subSymbols)));
    }

    /** Renders a rule as {@code <Parent> ::= <A> b}. */
    public String ruleToString(int ruleId) {
        Rule rule = rules.get(ruleId);
        StringBuilder sb = new StringBuilder(symbols.get(rule.symbolIndex()).name()).append(" ::=");
        for (int subId : rule.subSymbolIndices()) {
            sb.append(' ').append(symbols.get(subId).name());
        }
        return sb.toString();
    }

    public Builder toBuilder() {
        return new Builder()
                .name(name).version(version).author(author).about(about)
                .caseSensitive(caseSensitive).filename(filename)
                .symbols(symbols).charSets(charSets).rules(rules)
                .dfaStates(dfaStates).lalrStates(lalrStates)
                .startSymbolIndex(startSymbolIndex)
                .initialDfaState(initialDfaState).initialLalrState(initialLalrState)
                .eofSymbolIndex(eofSymbolIndex).errorSymbolIndex(errorSymbolIndex);
    }

    /** Fluent builder for {@link Language}. */
    public static final class Builder {
        private String name = "(Untitled)";
        private String version = "(Not Specified)";
        private String author = "(Unknown)";
        private String about = "";
        private boolean caseSensitive;
        private String filename = "";
        private List<Symbol> symbols = List.of();
        private List<CharSet> charSets = List.of();
        private List<Rule> rules = List.of();
        private List<DfaState> dfaStates = List.of();
        private List<LalrState> lalrStates = List.of();
        private int startSymbolIndex;
        private int initialDfaState;
        private int initialLalrState;
        private int eofSymbolIndex = -1;
        private int errorSymbolIndex = -1;

        public Builder name(String v) { this.name = v; return this; }
        public Builder version(String v) { this.version = v; return this; }
        public Builder author(String v) { this.author = v; return this; }
        public Builder about(String v) { this.about = v; return this; }
        public Builder caseSensitive(boolean v) { this.caseSensitive = v; return this; }
        public Builder filename(String v) { this.filename = v; return this; }
        public Builder symbols(List<Symbol> v) { this.symbols = v; return this; }
        public Builder charSets(List<CharSet> v) { this.charSets = v; return this; }
        public Builder rules(List<Rule> v) { this.rules = v; return this; }
        public Builder dfaStates(List<DfaState> v) { this.dfaStates = v; return this; }
        public Builder lalrStates(List<LalrState> v) { this.lalrStates = v; return this; }
        public Builder startSymbolIndex(int v) { this.startSymbolIndex = v; return this; }
        public Builder initialDfaState(int v) { this.initialDfaState = v; return this; }
        public Builder initialLalrState(int v) { this.initialLalrState = v; return this; }
        /** If never set, the last EOF-typed symbol is used. */
        public Builder eofSymbolIndex(int v) { this.eofSymbolIndex = v; return this; }
        /** If never set, the last Error-typed symbol is used. */
        public Builder errorSymbolIndex(int v) { this.errorSymbolIndex = v; return this; }

        public Language build() {
            return new Language(this);
        }
    }
}
