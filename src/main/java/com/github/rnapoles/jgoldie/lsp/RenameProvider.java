package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.grmc.ast.BuiltinCharSets;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Kind;
import com.github.rnapoles.jgoldie.lsp.GrammarDocument.Symbol;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Renames a {@code <nonterminal>}, {@code {set}} or terminal everywhere in the file. Only the name is replaced, the
 * {@code <} {@code >} or {@code {} {@code }} stay. The new name may be given with or without them.
 *
 * <p><b>Decisions:</b> names are case-insensitive, so every spelling is renamed; the new name must be valid for its
 * kind (the character classes of the meta-language) and must not already name a different definition of the same
 * kind; built-in sets such as {@code {Letter}} cannot be renamed.
 */
public final class RenameProvider {
    private static final Pattern NONTERMINAL_NAME = Pattern.compile("[A-Za-z0-9_.\\- ]+");
    private static final Pattern TERMINAL_NAME = Pattern.compile("[A-Za-z0-9_.\\-]+");

    /** A refused rename; the message is for the user. */
    public static final class RenameException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        RenameException(String message) {
            super(message);
        }
    }

    /** The range of the name and its current text, or null if there is nothing renamable under the cursor. */
    public Map<String, Object> prepare(GrammarDocument doc, int offset) {
        Symbol symbol = doc.symbolAt(offset);
        if (symbol == null) {
            return null;
        }
        checkRenamable(doc, symbol);
        return Json.obj("range", doc.positions().range(symbol.nameStart(), symbol.nameEnd()),
                "placeholder", symbol.name());
    }

    /** The edits, as a LSP {@code WorkspaceEdit}. */
    public Map<String, Object> rename(GrammarDocument doc, String uri, int offset, String requestedName) {
        Symbol symbol = doc.symbolAt(offset);
        if (symbol == null) {
            throw new RenameException("There is no nonterminal, set or terminal at this position");
        }
        checkRenamable(doc, symbol);
        String newName = strip(symbol.kind(), requestedName);
        validate(symbol.kind(), newName);
        String newKey = GrammarDocument.key(symbol.kind(), newName);
        if (!newKey.equals(symbol.key())
                && doc.symbols().stream().anyMatch(s -> s.definition() && s.key().equals(newKey))) {
            throw new RenameException("'" + newName + "' is already defined");
        }
        if (symbol.kind() == Kind.SET && !newKey.equals(symbol.key()) && isBuiltin(newName)) {
            throw new RenameException("'" + newName + "' is the name of a built-in set");
        }
        List<Object> edits = new ArrayList<>();
        for (Symbol s : doc.occurrencesOf(symbol)) {
            edits.add(Json.obj("range", doc.positions().range(s.nameStart(), s.nameEnd()), "newText", newName));
        }
        return Json.obj("changes", Json.obj(uri, edits));
    }

    private static void checkRenamable(GrammarDocument doc, Symbol symbol) {
        if (symbol.kind() == Kind.SET && isBuiltin(symbol.name())
                && doc.definitionsOf(symbol).isEmpty()) {
            throw new RenameException("'" + symbol.name() + "' is a built-in set and cannot be renamed");
        }
    }

    static boolean isBuiltin(String name) {
        return BuiltinCharSets.createTable().contains(name);
    }

    /** Drops the delimiters if the client sent {@code <Name>} or {@code {Name}}. */
    private static String strip(Kind kind, String name) {
        String s = kind == Kind.TERMINAL ? name.strip() : name;
        if (kind == Kind.NONTERMINAL && s.length() >= 2 && s.startsWith("<") && s.endsWith(">")) {
            return s.substring(1, s.length() - 1);
        }
        if (kind == Kind.SET && s.length() >= 2 && s.startsWith("{") && s.endsWith("}")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static void validate(Kind kind, String name) {
        if (name.isBlank()) {
            throw new RenameException("The new name must not be empty");
        }
        boolean ok = switch (kind) {
            case NONTERMINAL -> NONTERMINAL_NAME.matcher(name).matches();
            case TERMINAL -> TERMINAL_NAME.matcher(name).matches() && !name.startsWith("'");
            case SET -> name.chars().noneMatch(c -> c == '{' || c == '}' || c < 0x20 || c == 0x7F);
        };
        if (!ok) {
            throw new RenameException(switch (kind) {
                case NONTERMINAL -> "A nonterminal name may only contain letters, digits, spaces and _ - .";
                case TERMINAL -> "A terminal name may only contain letters, digits and _ - .";
                case SET -> "A set name must not contain { } or control characters";
            });
        }
        if (kind != Kind.TERMINAL && name.toLowerCase(Locale.ROOT).isBlank()) {
            throw new RenameException("The new name must not be empty");
        }
    }
}
