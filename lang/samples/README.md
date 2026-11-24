# Sample grammars

Small grammars, each with an input file, to learn the tool by running it. Run everything from the project root;
`goldie` stands for `java -jar target/goldie-1.0.jar`.

| Grammar | Input | Shows |
|---|---|---|
| `greeting.grm` | `greeting.txt` | The minimum: one terminal, one rule, a literal |
| `expressions.grm` | `expressions.expr` | Operator precedence, associativity, comments, function calls |
| `config.grm` | `config.ini` | Line-oriented syntax: `NewLine` as a token, `"Auto Whitespace" = False` |
| `json.grm` | `data.json` | A real format: escapes, numbers, a hand-written `Whitespace`, hex code points |
| `charcodes.grm` | `charcodes.txt` | Sets by code point: `{#65}`, `{&41}`, ranges `{&3B1 .. &3C9}`, lists `{&2C, &2E}` |
| `mini-sql.grm` | `query.sql` | Case-insensitive keywords (`"Case Sensitive" = False`) |
| `dangling-else.grm` | `if.txt` | A grammar with a shift-reduce conflict, and `--report` |
| `dangling-else-fixed.grm` | `if.txt` | The same language without the conflict |
| `errors/broken.grm` | | Deliberate mistakes, to read diagnostics |

## 1. Parse a file

`parse` accepts a `.grm` directly, so there is no separate compile step:

```
goldie parse lang/samples/greeting.txt --lang=lang/samples/greeting.grm --pretty
```

It writes the parse tree and the tokens as JSON (`--pto` and `--tko` choose the file names, `--no-pt` / `--no-tk`
skip one). With no output a file parsed cleanly; a syntax error prints its position and what was expected:

```
goldie parse lang/samples/expressions.expr --lang=lang/samples/expressions.grm --no-pt --no-tk
```

## 2. Compile to a `.cgt` and reuse it

```
goldie grmc lang/samples/json.grm -o json.cgt
goldie parse lang/samples/data.json --lang=json.cgt --no-pt --no-tk
```

A compiled table loads faster and is what other GOLD engines read. `--minimize` makes a smaller lexer,
`--gold` imitates GOLD's own output.

## 3. Debug the lexer with `lex`

`lex` lists the tokens with positions and the terminal that accepted each one, without parsing. Use it when a
pattern does not match what you expect:

```
goldie lex lang/samples/charcodes.txt --lang lang/samples/charcodes.grm
```

```
1:1-1:7    [0,6)    Hex                      "0xCAFE"
1:7-1:8    [6,7)    Whitespace (Whitespace)  " "
1:8-1:11   [7,10)   Greek                    "αβγ"
1:12-1:13  [11,12)  Copyright                "©"
1:14-1:19  [13,18)  Vowels                   "AEIOU"
...
```

Handy options: `-s` hides whitespace and comments, `--errors-only` shows only what could not be tokenized,
`--text "1 + 2"` lexes a string instead of a file.

## 4. Read diagnostics

```
goldie grmc lang/samples/errors/broken.grm --rich-diagnostics
```

shows each problem with the source line underlined, like a compiler. `--text-diagnostics` prints one line per
problem and `--json-diagnostics` prints JSON for editors. `goldie lint` adds style findings; the sample
grammars are left-recursive on purpose (that is the normal LALR style), so skip that check:

```
goldie lint lang/samples/expressions.grm --skip left-recursion
```

## 5. Understand a conflict

```
goldie grmc lang/samples/dangling-else.grm --report
```

warns `Shift-Reduce conflict, assuming shift` and writes `dangling-else.cgt.report.txt` with the LALR state, the
two competing actions and a shortest input that causes it (`if Id then Id . else`). Compile
`dangling-else-fixed.grm` the same way to see the conflict gone. `--dot` writes Graphviz diagrams of the lexer
and parser, and `--dot-tree <file>` draws the parse tree of a sample input.

## 6. Edit in an editor

Open any `.grm` here in an editor that runs the language server (see `docs/lsp-server.md`) to get squiggles for
the problems above, go to definition on `<Nonterminals>` and `{sets}`, rename and completion.

## Where to go next

* `docs/gold-meta-language-v5.md` describes every part of the `.grm` syntax: parameters, character sets, regular
  expressions, groups and virtual terminals.
* `lang/calc.grm` is a larger grammar that `goldie calc` runs interactively.
