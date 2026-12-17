# Language server for `.grm` grammars

`jgoldie-lsp` is a [Language Server Protocol](https://microsoft.github.io/language-server-protocol/) server for GOLD
grammar files. It gives any LSP-capable editor:

| Feature | LSP request | What it does |
|---|---|---|
| Squiggles | `textDocument/publishDiagnostics` | Syntax errors, undefined symbols and warnings from the grammar compiler, at the right range, plus [lint warnings](#lint-warnings) for a grammar that compiles |
| Go to definition | `textDocument/definition` | `<Nonterminal>`, `{Set}` and terminal names jump to where they are defined (all rules of a nonterminal) |
| Find references | `textDocument/references` | Every definition and use of the name under the cursor |
| Rename | `textDocument/prepareRename`, `textDocument/rename` | Renames a nonterminal, set or terminal everywhere in the file |
| Completion | `textDocument/completion` | Context-sensitive, see below |
| Quick fixes | `textDocument/codeAction` | Applies the compiler's suggestion, fixes undefined names and the start symbol, removes unused definitions; see [Quick fixes](#quick-fixes) |
| Hover | `textDocument/hover` | Rules, uses, FIRST/FOLLOW sets, set contents, character codes, parameter help; see [Hover](#hover) |
| Outline | `textDocument/documentSymbol`, `workspace/symbol` | Every parameter, set, terminal and rule; search over the open grammars |
| Format document | `textDocument/formatting` | The same formatter as `jgoldie fmt` ([docs/formatter.md](formatter.md)); one edit for the whole text, none if already formatted |
| Syntax highlighting | `textDocument/semanticTokens/full`, `.../range` | Marks every name, literal, operator and comment with a token type; colours are configurable, see [Syntax highlighting](#syntax-highlighting) |

## Build and launch

```
mvn verify
java -jar target/jgoldie-1.0-lsp.jar          # talks LSP on standard input / output
```

`mvn package` produces two jars: the command-line tool `jgoldie-1.0.jar` (needs `target/lib/`) and
`jgoldie-1.0-lsp.jar`. The server jar is self-contained: it needs only Java 21 or newer. Its JSON and JSON-RPC
layers are part of the project, so there are no third-party runtime dependencies to bundle (the `lib/` directory of
the other jar holds Pebble, which the server does not use). `--stdio` is accepted and ignored for clients that always
pass it; `--version` and `--help` print and exit.

Nothing but protocol messages is written to standard output; diagnostics about the server itself go to standard
error, which most editors show in their LSP log.

### Options

The same options work for `java -jar jgoldie-1.0-lsp.jar` and for `java -jar jgoldie-1.0.jar lsp`.

| Option | Meaning |
|---|---|
| `--stdio` | Talk LSP on standard input / output. This is the default when `--port` is not given. |
| `--port <n>` | Listen for a TCP client on port `n` instead (`0` picks a free port and prints it). |
| `--host <name>` | Address to listen on with `--port`. Default `127.0.0.1`, so only this computer can connect. `--host` needs `--port`. |
| `--colors <file>` | Properties file with the highlight colours (HTML hex colours), see [Syntax highlighting](#syntax-highlighting). Missing entries keep their defaults; an unreadable file is an error and exit code 1. |
| `--print-theme <editor>` | Do not start the server: print the settings (`vscode` or `neovim`) that apply the colours to the highlighting, and exit. |
| `--language-id <id>` | The VS Code language id / Neovim filetype of `.grm` files used in the printed settings. Default `grm`. |
| `-v`, `--verbose` | Print a banner (server and Java version, OS, process id, working directory, transport, host, port) and trace every connection and message (`<- method`, `-> response (id n)`). |

```
java -jar target/jgoldie-1.0-lsp.jar --port 2087 --verbose
```

All of this output goes to standard error, so it never mixes with the protocol on standard output. A TCP server
prints one line, `Goldie language server listening on <host>:<port>`, even without `--verbose`, so a script can read the port.

Decisions: a TCP server serves **one client at a time** and keeps listening after a client sends `exit` or disconnects
(each connection gets a fresh server with no state from the last one), because an editor that reconnects expects the same
port; stop the process to stop it. The protocol has no authentication, so use `--host 0.0.0.0` only on a trusted network.
A port that is taken, an unknown host or a bad number is an error message and exit code 1.

### Lifecycle

* `initialize` returns the capabilities above (full text sync, UTF-16 positions). Any other request before it gets
  error `-32002`; a second `initialize` gets `-32600`.
* `shutdown` returns `null`; afterwards only `exit` is accepted (other requests get `-32600`).
* `exit` stops the process with code `0` after a `shutdown` and `1` without one (as the specification says). The
  same happens if the input ends.

## Editor setup

Associate the files `*.grm` with the server. The server does not care about the language id.

**Neovim (0.11+)**

```lua
vim.filetype.add({ extension = { grm = 'gold' } })
vim.lsp.config('goldie', {
  cmd = { 'java', '-jar', '/path/to/jgoldie-lsp.jar' },
  filetypes = { 'gold' },
  root_markers = { '.git' },
})
vim.lsp.enable('goldie')
```

**Helix** (`languages.toml`)

```toml
[language-server.goldie]
command = "java"
args = ["-jar", "/path/to/jgoldie-lsp.jar"]

[[language]]
name = "gold-grammar"
scope = "source.grm"
file-types = ["grm"]
language-servers = ["goldie"]
```

**Emacs (eglot)**

```elisp
(add-to-list 'auto-mode-alist '("\\.grm\\'" . prog-mode))
(add-to-list 'eglot-server-programs '((prog-mode) . ("java" "-jar" "/path/to/jgoldie-lsp.jar")))
```
(Prefer a dedicated mode for `.grm` and put that mode in the list, so other `prog-mode` buffers do not start it.)

**Sublime Text** (package *LSP*, `LSP.sublime-settings`)

```json
{
  "clients": {
    "goldie": {
      "enabled": true,
      "command": ["java", "-jar", "/path/to/jgoldie-lsp.jar"],
      "selector": "source.grm"
    }
  }
}
```
Give `.grm` files the `source.grm` scope with a small syntax definition, or use a selector that matches your existing one.

**VS Code** has no built-in way to start an arbitrary server; use a generic LSP client extension, or a tiny extension
whose `activate` starts `new LanguageClient('goldie', { command: 'java', args: ['-jar', '/path/to/jgoldie-lsp.jar'] },
{ documentSelector: [{ language: 'gold', pattern: '**/*.grm' }] })` with `vscode-languageclient`.

**IntelliJ IDEA**: the *LSP4IJ* plugin can register a user-defined server with the command
`java -jar /path/to/jgoldie-lsp.jar` and the file pattern `*.grm`.

## Lint warnings

When the grammar compiles, the checks of `jgoldie lint` also show as warnings, at the definition they are about:

| `code` | Reported for | Tag |
|---|---|---|
| `unused-terminal` | a terminal no rule uses | Unnecessary (editors fade it) |
| `unreachable-nonterminal` | a rule the start symbol cannot reach | Unnecessary |
| `non-productive-nonterminal` | a nonterminal that derives no text (an error for the start symbol) | |
| `unreduced-rule` | a rule the parser table never reduces | |
| `left-recursion` | direct or indirect left recursion | off by default |

Direct left recursion is the normal way to write lists and expressions for an LALR parser, so `left-recursion` is **not**
reported unless asked for. The client chooses with `initializationOptions` of the `initialize` request:

```json
{ "lint": true, "lintInclude": ["left-recursion"], "lintSkip": ["never-reduced"] }
```

`lint: false` turns all lint warnings off; `lintInclude` adds checks to the default ones and `lintSkip` removes checks
(the names of `jgoldie lint --skip`: `unused-terminal`, `unreachable`, `non-productive`, `left-recursion`, `never-reduced`).
Compiler errors and warnings are always reported.

## Quick fixes

The client sends back the diagnostics at the cursor and the server answers with `quickfix` actions:

| Diagnostic | Fixes offered |
|---|---|
| Syntax error with a suggestion (`remove \`)\``, `add \`>\` here`) | The suggestion itself, marked as the preferred fix |
| `Nonterminal '<X>' is used in a rule but is never defined` | *Change to* up to three similarly spelt rule names (every use is changed); *Create rule for '<X>'* appended at the end of the file |
| `Character set is not defined: 'X'` | *Change to* a similar set (built-in ones included); *Create set '{X}'* |
| `No start symbol specified` / `Invalid start symbol` | *Set the start symbol to* the closest rule name and to the first rule |
| `unused-terminal` | *Remove the terminal*: its whole lines, and the blank line that separated it |
| `unreachable-nonterminal` | *Remove the rules of '<X>'*: every rule statement of that name |

When something else shares the line (a comment, another definition), only the definition's own text is removed.

## Hover

Markdown for what is under the cursor:

* `<Nonterminal>`: its rules as written, how often it is used, and **First** and **Follow** (with *end of input*) when
  the grammar compiled; *(can be empty)* if it derives nothing.
* `{Set}`: its definition; for a built-in set the size and first ranges (`10 characters: U+0030 \`0\`–U+0039 \`9\``).
* Terminal: its definition and uses.
* Character codes `{#65}`, `{&41 .. &46}`, `{&09, &20}`: the characters they stand for.
* `"Parameter"`: what it does.

## Outline

`textDocument/documentSymbol` returns one flat entry per definition in file order (parameter = property, nonterminal =
class, set = enum, terminal = constant) with the start of the body as detail; a nonterminal with several rule statements
has an entry for each. `workspace/symbol` searches the names (case-insensitive substring) in the documents that are open.

## Completion

What is offered depends on the text before the cursor:

| Cursor is | Offered |
|---|---|
| after `<` | nonterminal names (the closing `>` is added if missing) |
| after `{` | set names, then the built-in sets (`Letter`, `Digit`, `Printable`, ...) |
| after `"` at the start of a line | parameter names (`Name`, `Start Symbol`, `Case Sensitive`, ...) |
| in a rule body (after `::=` or `\|`) | `<Nonterminal>`s, terminal names, `\|` |
| in a terminal definition body | `{Set}`s, `\|` |
| in a set definition body | `{Set}`s, `+`, `-`, `\|` |
| after `"Start Symbol" =` | `<Nonterminal>`s |
| after `"Case Sensitive" =`, `"Auto Whitespace" =`, `"Character Mapping" =` | `True` / `False`; `Unicode` / `Windows-1252` / `ANSI` |
| after a definition's name | the `=` or `::=` that must follow |
| at the start of a line | snippets: `rule`, `set`, `terminal`, `"Start Symbol"`, `"Name"` and the other parameters |
| in a comment, `'literal'` or `[set literal]` | nothing |

Names are collected from the whole file, defined ones first.

## Syntax highlighting

The server answers `textDocument/semanticTokens/full` and `/range` (no `delta`). Each piece of a grammar belongs to a
category, which is sent as a standard LSP token type so that any theme already colours it sensibly:

| Category (key in the colour file) | Text | Token type | Modifier | Default colour |
|---|---|---|---|---|
| `parameter` | `"Start Symbol"`, `"Name"`, ... | `property` | | `#8E24AA` bold |
| `nonterminal` | `<Expression>` | `type` | `declaration` where defined | `#1565C0` |
| `set` | `{My Set}` defined in the file | `enum` | `declaration` where defined | `#2E7D32` |
| `builtinSet` | `{Letter}`, `{Digit}`, ... not defined in the file | `enum` | `defaultLibrary` | `#00897B` |
| `terminal` | terminal names where defined and where a rule uses them | `variable` | `declaration` where defined | `#AD1457` |
| `literal` | `'quoted text'`, characters of a pattern, parameter values | `string` | | `#E65100` |
| `setLiteral` | `[abc]` | `regexp` | | `#6A1B9A` |
| `operator` | `=` `::=` `\|` `+` `-` `?` `*` `(` `)` | `operator` | | `#546E7A` |
| `comment` | `! line` and `!* block *!` | `comment` | | `#78909C` italic |

The token carries the whole name including its brackets (`<Expr>`, `{Digit}`). A block comment over several lines
is sent as one token per line, because a client need not support tokens that span lines.

### The colour file

LSP has no way for a server to give a colour: the server says *what* a piece of text is, the editor's theme decides
the colour. The colours you configure are therefore turned into theme settings for your editor, and also served to
tools. Colours are written in a Java properties file (UTF-8), see the sample
[`jgoldie-lsp-colors.properties`](jgoldie-lsp-colors.properties), which lists every category with its default:

```properties
nonterminal = #1565C0        # HTML hex colour: #RGB, #RRGGBB or #RRGGBBAA, the # is optional
comment = #78909C
comment.style = italic       # any of: bold italic underline (space or comma separated)
```

Entries you leave out keep the built-in colour. A bad colour, a bad style or an unknown key is reported (on standard
error for the command line, in the server log otherwise) and the default is kept; it never stops the server.

The file can be given in three ways:

1. `--colors <file>` when starting the server (`java -jar jgoldie-1.0-lsp.jar --colors my-colors.properties`).
2. The `colorsFile` initialization option of `initialize` (`"initializationOptions": { "colorsFile": "/path/colors.properties" }`),
   which overrides `--colors` for that session. This is how an editor configuration can point at a per-user file.
3. `--print-theme <vscode|neovim> --colors <file>` to turn it into editor settings, below.

The colours in effect are also available to other tools with the custom request `goldie/highlightColors` (no
parameters). It returns, for each category, `color`, `style`, `tokenType` and `tokenModifiers`, and the legend:

```json
{ "categories": { "nonterminal": { "color": "#1565C0", "style": [], "tokenType": "type", "tokenModifiers": [] }, ... },
  "legend": { "tokenTypes": ["property", "type", ...], "tokenModifiers": ["declaration", "defaultLibrary"] } }
```

### Applying the colours in an editor

**`--colors` on its own does not recolour anything**: the editor draws the colours from its theme, so something on the
editor side has to put your colours there. For VS Code that is the extension below, which does it automatically; for
other editors use `--print-theme` or colour the token types yourself.

#### VS Code extension (automatic)

`editors/vscode` is a small VS Code extension that starts the server with your colours file and, once the server is up,
asks it for the colours (`goldie/highlightColors`) and writes them to your user setting
`editor.semanticTokenColorCustomizations` for `[grm]` files. Changing the colours file or any `goldie.*` setting
restarts the server and re-applies the colours.

```
mvn package                                   # builds target/jgoldie-1.0-lsp.jar
cd editors/vscode && npm install              # the only dependency is vscode-languageclient
npx @vscode/vsce package                      # makes goldie-grm-1.0.0.vsix; or press F5 in VS Code to try it from this folder
code --install-extension goldie-grm-1.0.0.vsix
```

Then in the VS Code settings:

| Setting | Meaning |
|---|---|
| `goldie.server.jar` | Path to `jgoldie-1.0-lsp.jar` (required) |
| `goldie.colorsFile` | Path to your colours properties file; empty uses the built-in colours |
| `goldie.applyColors` | `true` (default) writes the colours into your user settings; turn it off to manage `editor.semanticTokenColorCustomizations` yourself |
| `goldie.server.java`, `goldie.server.args` | The `java` command and extra server arguments such as `["--verbose"]` |

The command **Goldie: Apply Highlight Colors** re-applies the colours without restarting. The extension also registers
the `grm` language for `*.grm` files with `!` / `!* *!` comments and bracket pairs. Its colour conversion is a plain
function (`colors.js`) with Node tests: `npm test` in `editors/vscode`.

#### Other editors

Semantic highlighting must be on in the editor (it is on by default in VS Code and Neovim 0.9+ when the server
advertises it). To colour the tokens with your file, print the settings and paste them into your configuration:

```
java -jar jgoldie-1.0-lsp.jar --colors docs/jgoldie-lsp-colors.properties --print-theme vscode
java -jar jgoldie-1.0-lsp.jar --colors docs/jgoldie-lsp-colors.properties --print-theme neovim --language-id gold
```

* **VS Code**: prints a `settings.json` fragment, `"[grm]": { "editor.semanticTokenColorCustomizations": { "rules": {
  "type": { "foreground": "#1565C0" }, "enum:defaultLibrary": {...}, ... } } }`. The key in brackets is the language id
  of your `.grm` files (`--language-id`).
* **Neovim**: prints Lua, one `vim.api.nvim_set_hl(0, "@lsp.type.type.gold", { fg = "#1565C0" })` per category, for the
  filetype given with `--language-id`. Neovim has no alpha channel, so `#RRGGBBAA` colours are written as `#RRGGBB`.
* **Other editors** (Helix, Emacs, Sublime, IntelliJ): colour the token types of the table above in the editor's theme
  (the `type`, `enum`, `variable`, `string`, `regexp`, `operator`, `comment` and `property` scopes), or read the
  values from `goldie/highlightColors`.

## Design decisions

These points were not specified, so they follow from the existing code:

* **Diagnostics come from `GrammarCompiler`.** Its reports already have UTF-16 offsets, the unit LSP positions use
  (the `range` of `JsonDiagnosticRenderer` is the same conversion). Errors map to severity 1 and warnings to 2; `code`
  is the diagnostic kind (`unexpected-token`, `grammar`, ...) and `source` is `goldie`. An empty range (for example
  at the end of the input) is widened by one character, because editors draw no squiggle for an empty range.
* **Navigation does not use the compiler's result.** `GrammarDocument` indexes names from the lexer of the bundled
  GOLD meta-language plus line rules (a definition continues on the next line only after `=`/`::=`/`|`, or when the
  next line starts with `|`, `+` or `-`). The lexer never fails, so go to definition, rename and completion keep
  working while the grammar has errors, which is when they are needed.
* **Names are case-insensitive** (as in `NameTable`), so renaming `<expr>` also renames `<Expr>`. Only the name
  inside `<>` or `{}` is edited; the new name may be given with or without the delimiters.
* **Rename is checked**: the new name must be valid for its kind (the meta-language's character classes), must not
  already be defined as another name of that kind, and built-in sets cannot be renamed. A refused rename is a
  request error with a message the editor shows (code `-32803`).
* **Terminals** are included in definition/references/rename because they are used the same way. A terminal is
  referenced only by an unquoted name in a rule; literals such as `'+'` are not names. Multi-word terminal names
  (`Comment Line`) can be defined but, as in GOLD, not used in rules, so they have no references.
* **Full text sync.** The client sends the whole text on each change. Grammars are small and it cannot drift.
* **Compiling is debounced by the message queue.** After a `didChange`, diagnostics are published only when no more input is
  waiting, and always before the next request, so a burst of keystrokes compiles once.
* **One file at a time.** A `.grm` has no imports, so there is no workspace index; each open document is independent.
* **Highlighting uses the same index as navigation**, not the compiler, so it works while the file has errors. A set
  that the file does not define but GOLD does (`{Letter}`) is `builtinSet`; a set the file defines with the same name wins.
  Unquoted terminal text is a `terminal` where it is defined or used in a rule and a `literal` anywhere else.
* **Colours are not in the token stream.** The legend is fixed (it does not change with the colour file), so the file
  can be changed without clients having to re-read capabilities. Only `full` and `range` are offered; `delta` would
  save little for files this small.
* **A bad colour file never stops the server** (see above); an explicit `--colors` file that cannot be read does stop
  the command, because there is no editor yet to show the problem to.
* **Lint runs only on a grammar that compiles**, because the linter reads the compiled tables; the compiler's own
  messages come first and are always shown. Left recursion is off by default (see [Lint warnings](#lint-warnings)).
* **Fixes are computed from the document, not from message text**, except the two start-symbol messages and the
  undefined-set message, which the compiler reports without a position of their own. A fix is offered only for a
  diagnostic the client sends, so the editor decides what is relevant at the cursor. Similar names are found by edit
  distance ignoring case (at most 1 to 3 edits depending on the length, three suggestions).
* **FIRST and FOLLOW come from the last compile of the same text** and are left out while the grammar has errors.
  A literal that looks like a name (`'a'`) is shown without quotes, because the compiled tables do not record which
  terminals were literals.
* **Workspace symbols cover open documents only**: `.grm` files have no imports, so there is no project index.
* **Not included:** range formatting, semantic hover for terminals' regular expressions, and code actions that
  need more than one file.

## Code

All of it is in `com.github.rnapoles.jgoldie.lsp`: `LspMain` (entry point of the jar), `tools/LspCommand` (the options; also `jgoldie lsp`), `LspLauncher` (stdio or TCP), `LspBanner`, `LspServer` (lifecycle and routing),
`LspTransport` (`Content-Length` framing), `Json`, `Positions`, `GrammarDocument` (the index) and one provider per
feature: `DiagnosticsProvider`, `DefinitionProvider` (definition and references), `RenameProvider`,
`CompletionProvider`, `HighlightProvider` (semantic tokens), `CodeActionProvider` (with `Similarity`), `HoverProvider` (with `FirstFollowSets`), `OutlineProvider`, with `HighlightCategory`, `HighlightColors` (the colour file)
and `ThemePrinter`. Each has its own test file under `src/test/java/.../lsp`.
