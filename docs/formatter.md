# `jgoldie fmt`: the grammar formatter

```
jgoldie fmt lang/calc.grm              # print the formatted grammar
jgoldie fmt --write lang/*.grm         # rewrite the files that change, naming each
jgoldie fmt --check lang/*.grm         # list the files that need it, exit code 1 if any (for CI)
cat calc.grm | jgoldie fmt             # standard input to standard output
```

Options: `-w/--write`, `-c/--check`, `--eol lf|crlf`. One file prints to standard output; several need `--write`
or `--check`. In an editor, the language server offers the same thing as *Format Document*
([lsp-server.md](lsp-server.md)).

## What it changes

Only white space. The tokens and comments come out exactly as they went in.

```
"Name"     = 'Calc'                         "Name"           = 'Calc'
"Case Sensitive" = false          ==>       "Case Sensitive" = false

<Add Exp>     ::= <Add Exp> '+' <Mult Exp>  <Add Exp>    ::= <Add Exp> '+' <Mult Exp>
               |  <Mult Exp>                              |   <Mult Exp>
<Value> ::= '(' <Add Exp> ')'               <Value>      ::= '(' <Add Exp> ')'
```

| Rule | Detail |
|---|---|
| Operators line up | The `=` of consecutive parameters, sets or terminals, and the `::=` of consecutive rules, share a column: the longest head plus one space. Rules keep one column across blank lines (as in `calc.grm`); parameters, sets and terminals only line up when adjacent, and a comment line ends any group. |
| Continuation lines | A line that starts with `\|` (`+` or `-` in a set definition) puts it under the operator (under the middle `:` of `::=`) and lines its body up with the body above. A continuation line without one is indented to the body. |
| Spacing in rules | One space between tokens. |
| Spacing in terminals, sets, parameters | Kept: tokens that touch stay touching (`'-'?('0'\|{Digit}+)` is not pulled apart), any gap becomes one space. |
| Comments | Kept verbatim. A comment line between definitions goes to column 0, one inside a definition to the operator column, a trailing comment follows the code after two spaces. |
| Block comments | `!* ... *!`, and every line that touches one, are not changed at all. |
| Blank lines | At most one in a row; none at the start or end of the file. |
| Ends of lines | No trailing white space; exactly one line break at the end; the file's own style (LF or CRLF) is kept unless `--eol` says otherwise. |
| Encoding | UTF-8 (with or without byte-order mark) and UTF-16 with a byte-order mark are written back the same way. |

## What it never does

* It does not reorder, rename, merge or drop anything, and it does not add or remove line breaks: each line of a
  definition stays a line (so the meta-language's newline rules cannot be affected).
* It does not need a valid grammar. It works on the lexer's tokens, not the parse, so a file with a syntax or
  undefined-name error formats fine. A definition it does not recognise (its head and `=`/`::=` are on different
  lines, or it has a lexical error) is left as it is, only trailing white space removed.
* It checks itself: the result must have the same tokens and the same non-white-space text as the input, or
  `fmt` reports an internal error and writes nothing. Formatting twice gives the same result (the tests run every
  grammar in `lang/` through both).

## Decisions

These points were open, so they follow the sample grammars in `lang/`:

* Continuation bars sit one column in from `::=` and the body has two spaces after the bar, as in `calc.grm`, `json.grm` and `list.grm`.
* Alignment is per kind of definition so that a long terminal name does not widen the rule column.
* There is no line-length limit and no re-wrapping: where to break a long rule is a decision for the author.
* There are no options for the style itself; one style keeps diffs small across a team.

## Code

`com.github.rnapoles.jgoldie.format.GrammarFormatter` (the formatter and its checks), `tools.FmtCommand` (the command)
and the `textDocument/formatting` handler in `lsp.LspServer`.
