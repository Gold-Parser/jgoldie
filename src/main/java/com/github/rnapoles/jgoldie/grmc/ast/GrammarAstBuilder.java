package com.github.rnapoles.jgoldie.grmc.ast;

import com.github.rnapoles.jgoldie.grmc.Diagnostics;
import com.github.rnapoles.jgoldie.model.CharSet;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.SymbolType;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Walks the parse tree of a {@code .grm} file (as produced by {@code grm.cgt}) and fills a
 * {@link GrammarModel}. Every grammar rule of the grammar-language has a small handler registered under
 * its rule id, so the walk is a table lookup rather than a long if/else chain.
 */
public final class GrammarAstBuilder {
    private final GrammarModel model;
    private final Diagnostics diagnostics;
    private final GrammarTextReader text;
    private final CharSetResolver charSetResolver;

    private final Map<Integer, Consumer<Token>> definitions = new HashMap<>();
    private final Map<Integer, Consumer<Token>> contentLists = new HashMap<>();
    private final Map<Integer, Function<Token, CharSet>> setExpressions = new HashMap<>();
    private final Map<Integer, Function<Token, List<RegexSequence>>> regexAlternatives = new HashMap<>();
    private final Map<Integer, Function<Token, List<RegexItem>>> regexSequences = new HashMap<>();
    private final Map<Integer, Function<Token, RegexItem>> regexItems = new HashMap<>();
    private final Map<Integer, Kleene> kleeneRules = new HashMap<>();
    private final Map<Integer, Consumer<HandleContext>> handles = new HashMap<>();

    /** The non-terminal whose alternatives are currently being read, and the alternative being filled in. */
    private record HandleContext(Token token, NonTerminalDef nonTerminal) {}

    /**
     * @param grm        the grammar-language ({@code grm.cgt}) the tree was parsed with
     * @param model      receives everything the grammar defines
     * @param root       root of the parse tree; also the location of errors that have no better one
     */
    public GrammarAstBuilder(Language grm, GrammarModel model, Diagnostics diagnostics, Token root) {
        this.model = model;
        this.diagnostics = diagnostics;
        this.text = new GrammarTextReader(grm, diagnostics);
        this.charSetResolver = new CharSetResolver(model.charSets(), diagnostics, root);
        registerDefinitions(grm);
        registerSets(grm);
        registerRegexes(grm);
        registerRules(grm);
    }

    /** The resolver for named character sets (also used later when regexes are turned into automata). */
    public CharSetResolver charSetResolver() {
        return charSetResolver;
    }

    public void build(Token grammar) {
        // <Grammar> ::= <nl opt> <Content>
        readContent(grammar.child(1));
    }

    // ---- definitions ---------------------------------------------------------------------------

    private void registerDefinitions(Language grm) {
        contentLists.put(grm.ruleIdOf("<Content>", "<Content>", "<Definition>"), t -> {
            readContent(t.child(0));
            readContent(t.child(1));
        });
        contentLists.put(grm.ruleIdOf("<Content>", "<Definition>"), t -> readContent(t.child(0)));
        contentLists.put(grm.ruleIdOf("<Definition>", "<Parameter>"), t -> readContent(t.child(0)));
        contentLists.put(grm.ruleIdOf("<Definition>", "<Set Decl>"), t -> readContent(t.child(0)));
        contentLists.put(grm.ruleIdOf("<Definition>", "<Terminal Decl>"), t -> readContent(t.child(0)));
        contentLists.put(grm.ruleIdOf("<Definition>", "<Rule Decl>"), t -> readContent(t.child(0)));

        definitions.put(grm.ruleIdOf("<Parameter>", "ParameterName", "<nl opt>", "=", "<Parameter Body>", "<nl>"),
                this::readParameter);
        definitions.put(grm.ruleIdOf("<Set Decl>", "SetName", "<nl opt>", "=", "<Set Exp>", "<nl>"),
                this::readSetDeclaration);
        definitions.put(grm.ruleIdOf("<Terminal Decl>", "<Terminal Name>", "<nl opt>", "=", "<Reg Exp>", "<nl>"),
                this::readTerminalDeclaration);
        definitions.put(grm.ruleIdOf("<Rule Decl>", "Nonterminal", "<nl opt>", "::=", "<Handles>", "<nl>"),
                this::readRuleDeclaration);
    }

    private void readContent(Token token) {
        Consumer<Token> list = contentLists.get(token.ruleId());
        if (list != null) {
            list.accept(token);
            return;
        }
        Consumer<Token> definition = definitions.get(token.ruleId());
        if (definition == null) {
            throw new IllegalStateException("Unhandled token: " + token.name());
        }
        definition.accept(token);
    }

    private void readParameter(Token token) {
        String name = text.text(token.child(0));
        String value = text.text(token.child(3));
        String stripped = value.strip();

        switch (name.toLowerCase(Locale.ROOT)) {
            case "name" -> model.name(value);
            case "version" -> model.version(value);
            case "author" -> model.author(value);
            case "about" -> model.about(value);
            case "start symbol" -> {
                String clean = stripped;
                if (clean.length() >= 2 && clean.charAt(0) == '<' && clean.charAt(clean.length() - 1) == '>') {
                    clean = clean.substring(1, clean.length() - 1);
                    text.validateName(token.child(3), clean);
                }
                model.startSymbol(clean);
            }
            case "case sensitive" -> {
                switch (stripped.toLowerCase(Locale.ROOT)) {
                    case "true" -> model.caseSensitive(true);
                    case "false" -> model.caseSensitive(false);
                    default -> diagnostics.error(token,
                            "Invalid value for \"%s\" parameter: '%s'\nMust be true or false".formatted(name, stripped));
                }
            }
            case "auto whitespace" -> {
                switch (stripped.toLowerCase(Locale.ROOT)) {
                    case "true" -> model.autoWhitespace(true);
                    case "false" -> model.autoWhitespace(false);
                    default -> diagnostics.error(token,
                            "Invalid value for \"%s\" parameter: '%s'\nMust be true or false".formatted(name, stripped));
                }
            }
            case "virtual terminals" -> readVirtualTerminals(token, name, value);
            case "character mapping" -> {
                switch (stripped.toLowerCase(Locale.ROOT)) {
                    case "unicode" -> model.useAnsiMapping(false);
                    case "windows-1252", "ansi" -> model.useAnsiMapping(true);
                    default -> diagnostics.error(token,
                            ("Invalid value for \"%s\" parameter: '%s'\n"
                                    + "Must be Unicode, Windows-1252, or ANSI (same as Windows-1252)")
                                    .formatted(name, stripped));
                }
            }
            default -> {
                model.otherParameters().put(name, value);
                diagnostics.warning(token, "Unrecognized parameter: '%s'".formatted(name));
            }
        }
    }

    /** {@code "Virtual Terminals" = IndentInc IndentDec '==>'}: names separated by white space, or quoted text. */
    private void readVirtualTerminals(Token token, String parameter, String value) {
        List<String> names = new ArrayList<>();
        int i = 0;
        while (i < value.length()) {
            char c = value.charAt(i);
            if (Character.isWhitespace(c) || c == '|') {
                i++;
            } else if (c == '\'') {
                int end = value.indexOf('\'', i + 1);
                if (end < 0) {
                    diagnostics.error(token, "Invalid value for \"%s\" parameter: unterminated '...' literal".formatted(parameter));
                    return;
                }
                names.add(value.substring(i + 1, end));
                i = end + 1;
            } else {
                int end = i;
                while (end < value.length() && !Character.isWhitespace(value.charAt(end)) && value.charAt(end) != '\'') {
                    end++;
                }
                names.add(value.substring(i, end));
                i = end;
            }
        }
        if (names.isEmpty() || names.stream().anyMatch(String::isEmpty)) {
            diagnostics.error(token, ("Invalid value for \"%s\" parameter: list the terminals separated by spaces, "
                    + "for example IndentInc IndentDec or '==>' '<=='").formatted(parameter));
            return;
        }
        for (String name : names) {
            TerminalDef existing = model.terminals().get(name);
            if (existing != null && existing.explicit()) {
                diagnostics.warning(token, existing.isVirtual()
                        ? "Duplicate virtual terminal '%s'".formatted(name)
                        : "'%s' is already defined as a terminal; it cannot also be virtual".formatted(name));
            } else {
                // (a literal of the same text used in an earlier rule becomes the virtual terminal)
                model.terminals().put(name, new TerminalDef(true, SymbolType.TERMINAL, null));
            }
        }
    }

    private void readSetDeclaration(Token token) {
        String name = text.text(token.child(0));
        CharSet set = readSetExpression(token.child(3));
        if (model.charSets().contains(name)) {
            diagnostics.warning(token, "Set redefined: '{%s}'".formatted(name));
        } else {
            model.charSets().put(name, set);
        }
    }

    private void readTerminalDeclaration(Token token) {
        String name = text.text(token.child(0));
        TerminalDef existing = model.terminals().get(name);

        boolean duplicate = false;
        if (existing != null) {
            duplicate = true;
            if (name.equalsIgnoreCase(GrammarModel.WHITESPACE) && model.usingDefaultWhitespace()) {
                duplicate = false;
                model.usingDefaultWhitespace(false);
            } else if (!existing.explicit()) {
                // The name first appeared as a literal inside a rule; the real definition replaces it.
                duplicate = false;
            }
            if (duplicate) {
                diagnostics.warning(token, "Duplicate definition for the terminal '%s'".formatted(name));
            }
        }
        if (!duplicate) {
            SymbolType type = typeForTerminalName(name);
            model.terminals().put(name, new TerminalDef(true, type, readRegex(token.child(3))).at(token.child(0)));
        }
    }

    private static SymbolType typeForTerminalName(String name) {
        if (name.equalsIgnoreCase("Whitespace")) {
            return SymbolType.WHITESPACE;
        }
        if (name.equalsIgnoreCase("Comment Line")) {
            return SymbolType.COMMENT_LINE;
        }
        if (name.equalsIgnoreCase("Comment Start")) {
            return SymbolType.COMMENT_START;
        }
        if (name.equalsIgnoreCase("Comment End")) {
            return SymbolType.COMMENT_END;
        }
        return SymbolType.TERMINAL;
    }

    private void readRuleDeclaration(Token token) {
        String name = text.text(token.child(0));
        NonTerminalDef nonTerminal = model.nonTerminals().get(name);
        if (nonTerminal != null) {
            diagnostics.warning(token, "Rule was already defined for '<%s>'".formatted(name));
        } else {
            nonTerminal = new NonTerminalDef();
            model.nonTerminals().put(name, nonTerminal);
        }
        RuleDef first = new RuleDef(model.nextRuleOrder());
        first.setLocation(token);
        nonTerminal.rules().add(first);
        readHandles(token.child(3), nonTerminal);
    }

    // ---- character sets ------------------------------------------------------------------------

    private void registerSets(Language grm) {
        setExpressions.put(grm.ruleIdOf("<Set Exp>", "<Set Exp>", "<nl opt>", "+", "<Set Item>"),
                t -> readSetExpression(t.child(0)).union(readSetItem(t.child(3))));
        setExpressions.put(grm.ruleIdOf("<Set Exp>", "<Set Exp>", "<nl opt>", "-", "<Set Item>"),
                t -> readSetExpression(t.child(0)).minus(readSetItem(t.child(3))));
        setExpressions.put(grm.ruleIdOf("<Set Exp>", "<Set Item>"), t -> readSetItem(t.child(0)));
        setExpressions.put(grm.ruleIdOf("<Set Item>", "SetLiteral"), t -> CharSet.of(text.text(t.child(0))));
        setExpressions.put(grm.ruleIdOf("<Set Item>", "SetName"),
                t -> charSetResolver.resolve(text.text(t.child(0)), t.child(0)));
    }

    private CharSet readSetExpression(Token token) {
        return apply(setExpressions, token);
    }

    private CharSet readSetItem(Token token) {
        return apply(setExpressions, token);
    }

    // ---- regular expressions -------------------------------------------------------------------

    private void registerRegexes(Language grm) {
        regexAlternatives.put(grm.ruleIdOf("<Reg Exp>", "<Reg Exp>", "<nl opt>", "|", "<Reg Exp Seq>"),
                t -> append(readAlternatives(t.child(0)), readSequence(t.child(3))));
        regexAlternatives.put(grm.ruleIdOf("<Reg Exp>", "<Reg Exp Seq>"), t -> List.of(readSequence(t.child(0))));
        regexAlternatives.put(grm.ruleIdOf("<Reg Exp 2>", "<Reg Exp 2>", "|", "<Reg Exp Seq>"),
                t -> append(readAlternatives(t.child(0)), readSequence(t.child(2))));
        regexAlternatives.put(grm.ruleIdOf("<Reg Exp 2>", "<Reg Exp Seq>"), t -> List.of(readSequence(t.child(0))));

        regexSequences.put(grm.ruleIdOf("<Reg Exp Seq>", "<Reg Exp Seq>", "<Reg Exp Item>"),
                t -> append(readItems(t.child(0)), readItem(t.child(1))));
        regexSequences.put(grm.ruleIdOf("<Reg Exp Seq>", "<Reg Exp Item>"), t -> List.of(readItem(t.child(0))));

        regexItems.put(grm.ruleIdOf("<Reg Exp Item>", "SetLiteral", "<Kleene Opt>"),
                t -> new RegexItem(new RegexItem.Atom.SetLiteral(text.text(t.child(0))), readKleene(t.child(1))));
        regexItems.put(grm.ruleIdOf("<Reg Exp Item>", "SetName", "<Kleene Opt>"),
                t -> new RegexItem(new RegexItem.Atom.SetName(text.text(t.child(0)), t.child(0)), readKleene(t.child(1))));
        regexItems.put(grm.ruleIdOf("<Reg Exp Item>", "Terminal", "<Kleene Opt>"),
                t -> new RegexItem(new RegexItem.Atom.Literal(text.text(t.child(0))), readKleene(t.child(1))));
        regexItems.put(grm.ruleIdOf("<Reg Exp Item>", "(", "<Reg Exp 2>", ")", "<Kleene Opt>"),
                t -> new RegexItem(new RegexItem.Atom.Group(new RegexAst(readAlternatives(t.child(1)))),
                        readKleene(t.child(3))));

        kleeneRules.put(grm.ruleIdOf("<Kleene Opt>", "+"), Kleene.ONE_OR_MORE);
        kleeneRules.put(grm.ruleIdOf("<Kleene Opt>", "?"), Kleene.ZERO_OR_ONE);
        kleeneRules.put(grm.ruleIdOf("<Kleene Opt>", "*"), Kleene.ZERO_OR_MORE);
        kleeneRules.put(grm.ruleIdOf("<Kleene Opt>"), Kleene.ONE);
    }

    private RegexAst readRegex(Token token) {
        return new RegexAst(readAlternatives(token));
    }

    private List<RegexSequence> readAlternatives(Token token) {
        return apply(regexAlternatives, token);
    }

    private RegexSequence readSequence(Token token) {
        return new RegexSequence(readItems(token));
    }

    private List<RegexItem> readItems(Token token) {
        return apply(regexSequences, token);
    }

    private RegexItem readItem(Token token) {
        return apply(regexItems, token);
    }

    private Kleene readKleene(Token token) {
        Kleene kleene = kleeneRules.get(token.ruleId());
        if (kleene == null) {
            throw new IllegalStateException("Unhandled token: " + token.name());
        }
        return kleene;
    }

    private static <T> List<T> append(List<T> list, T last) {
        List<T> result = new ArrayList<>(list);
        result.add(last);
        return result;
    }

    // ---- rules (productions) -------------------------------------------------------------------

    private void registerRules(Language grm) {
        handles.put(grm.ruleIdOf("<Handles>", "<Handles>", "<nl opt>", "|", "<Handle>"), ctx -> {
            readHandles(ctx.token().child(0), ctx.nonTerminal());
            RuleDef alternative = new RuleDef(model.nextRuleOrder());
            alternative.setLocation(ctx.token());
            ctx.nonTerminal().rules().add(alternative);
            locate(alternative, ctx.token().child(3));
            readHandles(ctx.token().child(3), ctx.nonTerminal());
        });
        handles.put(grm.ruleIdOf("<Handles>", "<Handle>"), ctx -> {
            locate(currentRule(ctx.nonTerminal()), ctx.token().child(0));
            readHandles(ctx.token().child(0), ctx.nonTerminal());
        });
        handles.put(grm.ruleIdOf("<Handle>", "<Handle>", "<Symbol>"), ctx -> {
            readHandles(ctx.token().child(0), ctx.nonTerminal());
            readHandles(ctx.token().child(1), ctx.nonTerminal());
        });
        handles.put(grm.ruleIdOf("<Handle>"), ctx -> { /* an empty alternative has no symbols */ });
        handles.put(grm.ruleIdOf("<Symbol>", "Terminal"), ctx -> readTerminalSymbol(ctx.token(), ctx.nonTerminal()));
        handles.put(grm.ruleIdOf("<Symbol>", "Nonterminal"), ctx -> currentRule(ctx.nonTerminal()).symbols()
                .add(new RuleDef.SymbolRef(text.text(ctx.token().child(0)), true, ctx.token())));
    }

    /** Points the rule at its own symbols when it has any, keeping the wider location otherwise. */
    private static void locate(RuleDef rule, Token handle) {
        if (handle.span().endIndex() > handle.span().startIndex()) {
            rule.setLocation(handle);
        }
    }

    private void readHandles(Token token, NonTerminalDef nonTerminal) {
        Consumer<HandleContext> handler = handles.get(token.ruleId());
        if (handler == null) {
            throw new IllegalStateException("Unhandled token: " + token.name());
        }
        handler.accept(new HandleContext(token, nonTerminal));
    }

    private static RuleDef currentRule(NonTerminalDef nonTerminal) {
        return nonTerminal.rules().get(nonTerminal.rules().size() - 1);
    }

    private void readTerminalSymbol(Token token, NonTerminalDef nonTerminal) {
        String name = text.text(token.child(0));

        if (!model.terminals().contains(name)) {
            // A literal used directly in a rule defines a terminal that matches exactly that text.
            model.terminals().put(name, new TerminalDef(false, SymbolType.TERMINAL, RegexAst.literal(name)).at(token.child(0)));
        }
        TerminalDef terminal = model.terminals().get(name);
        boolean reserved = name.equalsIgnoreCase("Comment Line")
                || name.equalsIgnoreCase("Comment Start")
                || name.equalsIgnoreCase("Comment End")
                || terminal.type() == SymbolType.WHITESPACE
                || terminal.type() == SymbolType.COMMENT_LINE
                || terminal.type() == SymbolType.COMMENT_START
                || terminal.type() == SymbolType.COMMENT_END;
        if (reserved) {
            diagnostics.error(token, "Whitespace and comment symbols are not allowed in rules");
        }
        currentRule(nonTerminal).symbols().add(new RuleDef.SymbolRef(name, false, token));
    }

    private static <T> T apply(Map<Integer, Function<Token, T>> table, Token token) {
        Function<Token, T> handler = table.get(token.ruleId());
        if (handler == null) {
            throw new IllegalStateException("Unhandled token: " + token.name());
        }
        return handler.apply(token);
    }
}
