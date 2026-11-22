package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;

/** Writes every table of a {@link Language} as human-readable text. */
public final class CgtDumper {
    private final Writer out;
    private final String eol;

    /** @param eol the line terminator to emit after each line */
    public CgtDumper(Writer out, String eol) {
        this.out = out;
        this.eol = eol;
    }

    public void dump(Language lang, boolean includeFilename) {
        if (includeFilename) {
            line("File    : %s", lang.filename());
        }
        line("Name    : %s", lang.name());
        line("Version : %s", lang.version());
        line("Author  : %s", lang.author());
        line("About   : %s", lang.about());
        line("Case Sensitive : %s", lang.caseSensitive());
        line("");
        line("Start Symbol Index  : %s", lang.startSymbolIndex());
        line("EOF Symbol Index    : %s", lang.eofSymbolIndex());
        line("Error Symbol Index  : %s", lang.errorSymbolIndex());

        dumpSymbols(lang);
        dumpCharSets(lang);
        dumpDfa(lang);
        dumpRules(lang);
        dumpLalr(lang);
    }

    private void dumpSymbols(Language lang) {
        line("Symbol Table (Length %s) ->", lang.symbols().size());
        for (int i = 0; i < lang.symbols().size(); i++) {
            Symbol sym = lang.symbol(i);
            line("  [%-4s] : %-12s: %s", i, sym.type().displayName(), sym.name());
        }
        line("");
    }

    private void dumpCharSets(Language lang) {
        line("Character Set Table (Length %s) ->", lang.charSets().size());
        for (int i = 0; i < lang.charSets().size(); i++) {
            line("  [%-4s] : %s", i, lang.charSet(i).toRawChars());
        }
        line("");
    }

    private void dumpDfa(Language lang) {
        line("Initial DFA State : %s", lang.initialDfaState());
        line("DFA Table (Length %s) ->", lang.dfaStates().size());
        for (int i = 0; i < lang.dfaStates().size(); i++) {
            DfaState state = lang.dfaState(i);
            line("  [%-4s] : Accept Symbol #%s: %s, %s Edge%s", i, state.acceptSymbolIndex(), state.accept(),
                    state.edges().size(), pluralSuffix(state.edges().size()));
            for (int e = 0; e < state.edges().size(); e++) {
                DfaEdge edge = state.edges().get(e);
                line("           [%-4s] : Char Set #%-4s : Target DFA State #%-4s",
                        e, edge.charSetIndex(), edge.targetStateIndex());
            }
        }
        line("");
    }

    private void dumpRules(Language lang) {
        line("Rule Table (Length %s) ->", lang.rules().size());
        for (int i = 0; i < lang.rules().size(); i++) {
            Rule rule = lang.rule(i);
            StringBuilder sb = new StringBuilder(lang.symbol(rule.symbolIndex()).name()).append(" ::=");
            rule.subSymbolIndices().forEach(id -> sb.append(' ').append(lang.symbol(id).name()));
            line("  [%-4s] : %s", i, sb);
        }
        line("");
    }

    private void dumpLalr(Language lang) {
        line("Initial LALR State : %s", lang.initialLalrState());
        line("LALR State Table (Length %s) ->", lang.lalrStates().size());
        for (int i = 0; i < lang.lalrStates().size(); i++) {
            LalrState state = lang.lalrState(i);
            line("  [%-4s] : %s Action%s", i, state.actions().size(), pluralSuffix(state.actions().size()));
            for (int a = 0; a < state.actions().size(); a++) {
                LalrAction action = state.actions().get(a);
                line("           [%-4s] : If '%s' (#%s), %s%s", a, lang.symbol(action.symbolId()).name(),
                        action.symbolId(), action.type().displayName(), describeTarget(lang, action));
            }
        }
        line("");
    }

    private static String describeTarget(Language lang, LalrAction action) {
        return switch (action.type()) {
            case SHIFT -> " to LALR State #" + action.target();
            case GOTO -> " LALR State #" + action.target();
            case REDUCE -> " to %s (Rule #%s)".formatted(
                    lang.symbol(lang.rule(action.target()).symbolIndex()).name(), action.target());
            case ACCEPT -> " (Unused Index #%s)".formatted(action.target());
        };
    }

    /** "s" for none, " ->" for one, "s ->" for several: {@code 0 Edges}, {@code 1 Edge ->}, {@code 2 Edges ->}. */
    private static String pluralSuffix(int count) {
        return count == 0 ? "s" : count == 1 ? " ->" : "s ->";
    }

    private void line(String format, Object... args) {
        try {
            out.write(args.length == 0 ? format : format.formatted(args));
            out.write(eol);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
