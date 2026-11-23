# Language server for `.grm` grammars

`goldie-lsp` is a [Language Server Protocol](https://microsoft.github.io/language-server-protocol/) server for GOLD
grammar files. It gives any LSP-capable editor:

| Feature | LSP request | What it does |
|---|---|---|
| Squiggles | `textDocument/publishDiagnostics` | Syntax errors, undefined symbols and warnings from the grammar compiler, at the right range |
| Go to definition | `textDocument/definition` | `<Nonterminal>`, `{Set}` and terminal names jump to where they are defined (all rules of a nonterminal) |
| Find references | `textDocument/references` | Every definition and use of the name under the cursor |
| Rename | `textDocument/prepareRename`, `textDocument/rename` | Renames a nonterminal, set or terminal everywhere in the file |
| Completion | `textDocument/completion` | Context-sensitive, see below |

## Build and launch

```
mvn verify
java -jar target/goldie-1.0-lsp.jar          # talks LSP on standard input / output
```

`mvn package` produces two jars: the command-line tool `goldie-1.0.jar` (needs `target/lib/`) and
`goldie-1.0-lsp.jar`. The server jar is self-contained: it needs only Java 21 or newer. Its JSON and JSON-RPC
layers are part of the project, so there are no third-party runtime dependencies to bundle (the `lib/` directory of
the other jar holds Pebble, which the server does not use). `--stdio` is accepted and ignored for clients that always
pass it; `--version` and `--help` print and exit.

Nothing but protocol messages is written to standard output; diagnostics about the server itself go to standard
error, which most editors show in their LSP log.

### Options

The same options work for `java -jar goldie-1.0-lsp.jar` and for `java -jar goldie-1.0.jar lsp`.

| Option | Meaning |
|---|---|
| `--stdio` | Talk LSP on standard input / output. This is the default when `--port` is not given. |
| `--port <n>` | Listen for a TCP client on port `n` instead (`0` picks a free port and prints it). |
| `--host <name>` | Address to listen on with `--port`. Default `127.0.0.1`, so only this computer can connect. `--host` needs `--port`. |
| `-v`, `--verbose` | Print a banner (server and Java version, OS, process id, working directory, transport, host, port) and trace every connection and message (`<- method`, `-> response (id n)`). |

```
java -jar target/goldie-1.0-lsp.jar --port 2087 --verbose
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
  cmd = { 'java', '-jar', '/path/to/goldie-lsp.jar' },
  filetypes = { 'gold' },
  root_markers = { '.git' },
})
vim.lsp.enable('goldie')
```

**Helix** (`languages.toml`)

```toml
[language-server.goldie]
command = "java"
args = ["-jar", "/path/to/goldie-lsp.jar"]

[[language]]
name = "gold-grammar"
scope = "source.grm"
file-types = ["grm"]
language-servers = ["goldie"]
```

**Emacs (eglot)**

```elisp
(add-to-list 'auto-mode-alist '("\\.grm\\'" . prog-mode))
(add-to-list 'eglot-server-programs '((prog-mode) . ("java" "-jar" "/path/to/goldie-lsp.jar")))
```
(Prefer a dedicated mode for `.grm` and put that mode in the list, so other `prog-mode` buffers do not start it.)

**Sublime Text** (package *LSP*, `LSP.sublime-settings`)

```json
{
  "clients": {
    "goldie": {
      "enabled": true,
      "command": ["java", "-jar", "/path/to/goldie-lsp.jar"],
      "selector": "source.grm"
    }
  }
}
```
Give `.grm` files the `source.grm` scope with a small syntax definition, or use a selector that matches your existing one.

**VS Code** has no built-in way to start an arbitrary server; use a generic LSP client extension, or a tiny extension
whose `activate` starts `new LanguageClient('goldie', { command: 'java', args: ['-jar', '/path/to/goldie-lsp.jar'] },
{ documentSelector: [{ language: 'gold', pattern: '**/*.grm' }] })` with `vscode-languageclient`.

**IntelliJ IDEA**: the *LSP4IJ* plugin can register a user-defined server with the command
`java -jar /path/to/goldie-lsp.jar` and the file pattern `*.grm`.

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
| after `"Case Sensitive" =`, `"Character Mapping" =` | `True` / `False`; `Unicode` / `Windows-1252` / `ANSI` |
| after a definition's name | the `=` or `::=` that must follow |
| at the start of a line | snippets: `rule`, `set`, `terminal`, `"Start Symbol"`, `"Name"` and the other parameters |
| in a comment, `'literal'` or `[set literal]` | nothing |

Names are collected from the whole file, defined ones first.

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
* **Not included:** hover, formatting, semantic tokens, code actions (the compiler's `suggestion` could become quick
  fixes later) and `textDocument/documentSymbol`.

## Code

All of it is in `com.github.rnapoles.jgoldie.lsp`: `LspMain` (entry point of the jar), `tools/LspCommand` (the options; also `goldie lsp`), `LspLauncher` (stdio or TCP), `LspBanner`, `LspServer` (lifecycle and routing),
`LspTransport` (`Content-Length` framing), `Json`, `Positions`, `GrammarDocument` (the index) and one provider per
feature: `DiagnosticsProvider`, `DefinitionProvider` (definition and references), `RenameProvider`,
`CompletionProvider`. Each has its own test file under `src/test/java/.../lsp`.
