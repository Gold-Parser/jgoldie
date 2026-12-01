package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.grmc.ast.GrammarModel;
import com.github.rnapoles.jgoldie.grmc.ast.NameTable;
import com.github.rnapoles.jgoldie.grmc.ast.NonTerminalDef;
import com.github.rnapoles.jgoldie.grmc.ast.RegexAst;
import com.github.rnapoles.jgoldie.grmc.ast.RuleDef;
import com.github.rnapoles.jgoldie.grmc.ast.TerminalDef;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Numbers a grammar's symbols (EOF, Error, Whitespace, the other terminals, then the non-terminals) and
 * turns its rules into index form.
 */
final class SymbolTables {
    static final int EOF = 0;
    static final int ERROR = 1;
    static final int WHITESPACE = 2;

    private final List<Symbol> symbols = new ArrayList<>();
    private final List<Rule> rules = new ArrayList<>();
    private final List<Token> ruleLocations = new ArrayList<>();
    private int firstNonTerminalId;
    private int startSymbolIndex;

    List<Symbol> symbols() { return symbols; }
    List<Rule> rules() { return rules; }

    /** Where rule {@code id} is written in the grammar source; null if unknown. */
    Token ruleLocation(int id) { return id >= 0 && id < ruleLocations.size() ? ruleLocations.get(id) : null; }
    /** The number of terminals (they all precede the non-terminals). */
    int terminalCount() { return firstNonTerminalId; }
    int startSymbolIndex() { return startSymbolIndex; }

    /**
     * Assigns symbol ids. Reports (and stops at) problems that make the rest of compilation meaningless:
     * a missing start symbol or a rule that mentions a non-terminal that is never defined.
     *
     * @return false if such a problem was found
     */
    boolean assignSymbols(GrammarModel model, boolean goldCompatibility, Diagnostics diagnostics, Token root) {
        model.terminals().remove("EOF");
        model.terminals().remove("Error");
        symbols.add(new Symbol("EOF", SymbolType.EOF, EOF));
        symbols.add(new Symbol("Error", SymbolType.ERROR, ERROR));
        symbols.add(new Symbol(GrammarModel.WHITESPACE, SymbolType.WHITESPACE, WHITESPACE));

        addTerminals(model, goldCompatibility);
        if (model.autoWhitespace() && model.terminals().get(GrammarModel.WHITESPACE).regex() == null) {
            model.terminals().put(GrammarModel.WHITESPACE, defaultWhitespace(model));
        }
        firstNonTerminalId = symbols.size();
        addNonTerminals(model, goldCompatibility);

        boolean ok = checkReferences(model, diagnostics, root);
        return resolveStartSymbol(model, diagnostics, root) && ok;
    }

    private static TerminalDef defaultWhitespace(GrammarModel model) {
        String set = model.useAnsiMapping() ? "Whitespace" : "All Whitespace";
        TerminalDef whitespace = new TerminalDef(true, SymbolType.WHITESPACE, RegexAst.oneOrMoreOf(set));
        whitespace.id(WHITESPACE);
        return whitespace;
    }

    private void addTerminals(GrammarModel model, boolean goldCompatibility) {
        List<NameTable.Entry<TerminalDef>> sorted = model.terminals().sortedEntries();
        if (goldCompatibility) {
            // GOLD numbers terminals that only appear as literals in rules before the declared ones.
            sorted.stream().filter(e -> !e.value().explicit()).forEach(this::addTerminal);
            sorted.stream().filter(e -> e.value().explicit()).forEach(this::addTerminal);
        } else {
            sorted.forEach(this::addTerminal);
        }
    }

    private void addTerminal(NameTable.Entry<TerminalDef> entry) {
        TerminalDef terminal = entry.value();
        if (entry.name().equalsIgnoreCase(GrammarModel.WHITESPACE)) {
            terminal.id(WHITESPACE);
        } else {
            terminal.id(symbols.size());
            symbols.add(new Symbol(entry.name(), terminal.type(), terminal.id()));
        }
    }

    private void addNonTerminals(GrammarModel model, boolean goldCompatibility) {
        List<NameTable.Entry<NonTerminalDef>> entries =
                goldCompatibility ? model.nonTerminals().sortedEntries() : model.nonTerminals().entries();
        for (NameTable.Entry<NonTerminalDef> entry : entries) {
            entry.value().id(symbols.size());
            symbols.add(new Symbol("<" + entry.name() + ">", SymbolType.NON_TERMINAL, entry.value().id()));
        }
    }

    private static boolean checkReferences(GrammarModel model, Diagnostics diagnostics, Token root) {
        boolean ok = true;
        Set<String> reported = new HashSet<>();
        for (NonTerminalDef nonTerminal : model.nonTerminals().values()) {
            for (RuleDef rule : nonTerminal.rules()) {
                for (RuleDef.SymbolRef ref : rule.symbols()) {
                    boolean undefined = ref.nonTerminal() && !model.nonTerminals().contains(ref.name());
                    if (undefined && reported.add(ref.name().toLowerCase())) {
                        diagnostics.error(ref.location() != null ? ref.location() : root,
                                "Nonterminal '<%s>' is used in a rule but is never defined".formatted(ref.name()));
                        ok = false;
                    }
                }
            }
        }
        return ok;
    }

    private boolean resolveStartSymbol(GrammarModel model, Diagnostics diagnostics, Token root) {
        if (model.startSymbol() == null) {
            diagnostics.error(root, "No start symbol specified");
            return false;
        }
        NonTerminalDef start = model.nonTerminals().get(model.startSymbol());
        if (start == null) {
            diagnostics.error(root, "Invalid start symbol: '%s'".formatted(model.startSymbol()));
            return false;
        }
        startSymbolIndex = start.id();
        return true;
    }

    /** Converts every rule to symbol indices, in the order GOLD (or the declaration order) would number them. */
    void assignRules(GrammarModel model, boolean goldCompatibility) {
        record Pending(int order, int lhs, RuleDef rule) {}
        List<Pending> pending = new ArrayList<>();
        for (NonTerminalDef nonTerminal : model.nonTerminals().values()) {
            for (RuleDef rule : nonTerminal.rules()) {
                pending.add(new Pending(rule.sourceOrder(), nonTerminal.id(), rule));
            }
        }
        if (goldCompatibility) {
            pending.sort(Comparator.comparingInt(Pending::order));
        }
        for (Pending p : pending) {
            List<Integer> subSymbols = new ArrayList<>();
            for (RuleDef.SymbolRef ref : p.rule().symbols()) {
                subSymbols.add(ref.nonTerminal()
                        ? model.nonTerminals().get(ref.name()).id()
                        : terminalIndex(model, ref.name()));
            }
            rules.add(new Rule(p.lhs(), subSymbols));
            ruleLocations.add(p.rule().location());
        }
    }

    /** The reserved {@code EOF} and {@code Error} terminals are not in the model's table but may appear in rules. */
    private static int terminalIndex(GrammarModel model, String name) {
        if (name.equalsIgnoreCase("Error")) {
            return ERROR;
        }
        if (name.equalsIgnoreCase("EOF")) {
            return EOF;
        }
        return model.terminals().get(name).id();
    }
}
