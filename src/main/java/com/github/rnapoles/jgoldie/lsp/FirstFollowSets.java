package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * FIRST and FOLLOW sets of a compiled grammar's nonterminals, by the usual fixed-point computation over its rules.
 * FOLLOW of the start symbol contains the end of input, shown as {@code end of input}.
 */
final class FirstFollowSets {
    static final String END = "end of input";

    private final Language language;
    private final Set<Integer> nullable = new HashSet<>();
    private final Map<Integer, Set<Integer>> first = new HashMap<>();
    private final Map<Integer, Set<Integer>> follow = new HashMap<>();

    FirstFollowSets(Language language) {
        this.language = language;
        computeFirst();
        computeFollow();
    }

    private boolean isNonTerminal(int symbol) {
        return language.symbol(symbol).type() == SymbolType.NON_TERMINAL;
    }

    private void computeFirst() {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Rule rule : language.rules()) {
                int head = rule.symbolIndex();
                Set<Integer> set = first.computeIfAbsent(head, k -> new HashSet<>());
                boolean allNullable = true;
                for (int symbol : rule.subSymbolIndices()) {
                    if (isNonTerminal(symbol)) {
                        changed |= set.addAll(first.getOrDefault(symbol, Set.of()));
                        if (!nullable.contains(symbol)) {
                            allNullable = false;
                            break;
                        }
                    } else {
                        changed |= set.add(symbol);
                        allNullable = false;
                        break;
                    }
                }
                if (allNullable) {
                    changed |= nullable.add(head);
                }
            }
        }
    }

    private void computeFollow() {
        int end = language.eofSymbolIndex();
        follow.computeIfAbsent(language.startSymbolIndex(), k -> new HashSet<>()).add(end);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Rule rule : language.rules()) {
                List<Integer> symbols = rule.subSymbolIndices();
                for (int i = 0; i < symbols.size(); i++) {
                    int symbol = symbols.get(i);
                    if (!isNonTerminal(symbol)) {
                        continue;
                    }
                    Set<Integer> target = follow.computeIfAbsent(symbol, k -> new HashSet<>());
                    boolean restNullable = true;
                    for (int j = i + 1; j < symbols.size() && restNullable; j++) {
                        int next = symbols.get(j);
                        if (isNonTerminal(next)) {
                            changed |= target.addAll(first.getOrDefault(next, Set.of()));
                            restNullable = nullable.contains(next);
                        } else {
                            changed |= target.add(next);
                            restNullable = false;
                        }
                    }
                    if (restNullable) {
                        changed |= target.addAll(follow.getOrDefault(rule.symbolIndex(), Set.of()));
                    }
                }
            }
        }
    }

    /** The nonterminal's symbol index from its name without brackets, ignoring case; -1 if there is none. */
    int indexOf(String nonterminal) {
        String wanted = "<" + nonterminal + ">";
        return language.symbols().stream().filter(s -> s.type() == SymbolType.NON_TERMINAL
                && s.name().equalsIgnoreCase(wanted)).mapToInt(s -> s.id()).findFirst().orElse(-1);
    }

    boolean isNullable(int nonterminal) {
        return nullable.contains(nonterminal);
    }

    Set<String> first(int nonterminal) {
        return names(first.getOrDefault(nonterminal, Set.of()));
    }

    Set<String> follow(int nonterminal) {
        return names(follow.getOrDefault(nonterminal, Set.of()));
    }

    /** Sorted display names: {@code Number}, {@code '+'}, {@code end of input}. */
    private Set<String> names(Set<Integer> symbols) {
        Set<String> names = new TreeSet<>();
        for (int s : symbols) {
            names.add(display(s));
        }
        return new LinkedHashSet<>(names);
    }

    private String display(int symbol) {
        if (symbol == language.eofSymbolIndex()) {
            return END;
        }
        String name = language.symbol(symbol).name();
        return name.matches("[A-Za-z][A-Za-z0-9_.\\- ]*") ? name : "'" + name + "'";
    }
}
