# Sample program templates

A GOLD *program template* (`.pgt`) is a text file with tags and `%Variables%`. Expanded against a grammar, it produces a
*skeleton program*: constants for every symbol and rule, tables, whatever the template spells out. These nine samples
cover every feature of the format, one idea each, so each file is short enough to read in one go. Run everything from
the project root; `goldie` stands for `java -jar target/goldie-1.0.jar`.

## Use a template

```
goldie skeleton lang/samples/templates/01-header.pgt lang/calc.grm
goldie skeleton lang/samples/templates/03-constants-java.pgt lang/calc.cgt -o Constants.java
goldie skeleton --info lang/samples/templates/01-header.pgt
```

The grammar can be a `.grm` (compiled first) or a compiled `.cgt`. Without `-o` the output is named after the grammar
and the template's `##FILE-EXTENSION` (`Calc.txt`). `--info` shows the template's header and notes and generates
nothing. `--eol lf|crlf|platform` and `--charset` set the line endings and encoding of the output.

To expand all of them into `lang/samples/templates/out/`:

```
sh lang/samples/templates/generate.sh              # Windows: lang\samples\templates\generate.bat
sh lang/samples/templates/generate.sh my.grm       # another grammar
```

## What each sample shows

| Template | Features |
|---|---|
| `01-header.pgt` | the header tags `##TEMPLATE-NAME`, `##LANGUAGE`, `##ENGINE-NAME`, `##SYSTEM-VERSION`, `##AUTHOR`, `##FILE-EXTENSION`, and the `##NOTES` ... `##END-NOTES` block; `##PARAMETERS` |
| `02-parameters.pgt` | every `##PARAMETERS` variable with its `.XML` and `.Java` forms, the output-file variables, `##TRUE-VALUE`, `##FALSE-VALUE`, `##UNSET-VALUE` |
| `03-constants-java.pgt` | the classic use: `##SYMBOL-TABLE`, `##SYMBOLS`, `##RULE-TABLE`, `##RULES`, `%ID%`, `%ID.Padded%`, `%Value.Padded%`, `%Description%`; the `##ID-CASE`, `##ID-SEPARATOR`, `##ID-SYMBOL-PREFIX`, `##ID-RULE-PREFIX` settings; `%Name.Java%` in a string |
| `04-enum-delimiter.pgt` | `##DELIMITER` and `%Delimiter%` (a comma on every row but the last), `%Kind%`, more than one `##PARAMETERS` block |
| `05-identifier-settings.pgt` | every `##ID-CASE` value, empty separator and prefix (`''`), `##ID-USE-RULE-BODY`, settings inside a block versus between blocks |
| `06-rules-and-symbols.pgt` | `##RULES` with the nested `##RULE-SYMBOLS`, `%NonterminalIndex%`, `%SymbolCount%`, `%SymbolIndex%`, an outer `%Index%` seen from the inner block, and the alternative spellings `##PROPERTIES`, `##PRODUCTIONS`, `##PRODUCTION-TABLE`, `##PRODUCTION-SYMBOLS` |
| `07-char-sets.pgt` | `##CHAR-SET-TABLE`, `##CHAR-SETS`, `##CHARS`, `%CharCount%`, `%Chars.List%`, `%Chars.RangeList%`, `%Chars.XML%`, `%UnicodeIndex%`, `##RANGE-CHARS`, quoted values |
| `08-lexer-and-parser-tables.pgt` | `##DFA-TABLE`, `##DFA-STATES`, `##DFA-EDGES`, `##LALR-TABLE`, `##LALR-STATES`, `##LALR-ACTIONS`, `%InitialState%`, `%AcceptIndex%`, `%Action%`, `%Action.Name%`, `%COL:n%` |
| `09-text-and-escapes.pgt` | plain text: `%%`, `%Unknown%` left alone, `##` inside a line, quoted header values, an extension with a dot, any capitalisation of a variable, a last line without a line break |

## The format in brief

| Part | Rule |
|---|---|
| Tags | A line that is only `##NAME [value]` is a tag; any other line is text copied to the output. |
| Header tags | `##TEMPLATE-NAME`, `##LANGUAGE`, `##ENGINE-NAME`, `##SYSTEM-VERSION`, `##AUTHOR`, `##FILE-EXTENSION`, `##NOTES`: top level only. |
| Settings | `##ID-CASE`, `##ID-SEPARATOR`, `##ID-SYMBOL-PREFIX`, `##ID-RULE-PREFIX`, `##ID-USE-RULE-BODY`, `##DELIMITER`, `##RANGE-CHARS`, `##TRUE-VALUE`, `##FALSE-VALUE`, `##UNSET-VALUE`. Between blocks they apply to everything after; inside a block they apply to that whole block, and to the blocks inside it. |
| Quoted values | `'text'` loses its quotes and the spaces inside them: `' , '` is `,`, `' '` is empty, `''` is empty. |
| Blocks | `##NAME` ... `##END-NAME`. A *table* block (`##PARAMETERS`, `##…-TABLE`) is written once; the others repeat their body for each row. |
| Nesting | `##RULE-SYMBOLS` goes in `##RULES`, `##CHARS` in `##CHAR-SETS`, `##DFA-EDGES` in `##DFA-STATES`, `##LALR-ACTIONS` in `##LALR-STATES`. The row blocks may also stand alone, or inside their table block. |
| Variables | `%Name%` or `%Name.Modifier%`, any capitalisation, known only inside the blocks that define them. A name that is not a variable is left as written. |
| Modifiers | `.XML` escapes for XML, `.Java` for a Java string, `.Padded` pads to the widest value. |
| Special | `%%` is a percent sign; `%COL:n%` pads with spaces to column `n`; `%Delimiter%` is the `##DELIMITER` text on all rows but the last. |

All blocks and variables are listed in [`docs/pgt-to-pebble-mapping.md`](../../../docs/pgt-to-pebble-mapping.md), next
to the Pebble expression each one becomes.

## Use them with Pebble

```
goldie pgt2pebble lang/samples/templates/03-constants-java.pgt -o Constants.peb
goldie pebble Constants.peb lang/calc.cgt -o Constants.java
```

`pgt2pebble` converts a template into a [Pebble](https://pebbletemplates.io/) template that produces the same
output. Two things of these samples are not carried over: `%COL:n%` stays as text (Pebble has no equivalent; align
with the `Padded` variables instead), and `##TRUE-VALUE`, `##FALSE-VALUE` and `##UNSET-VALUE` are read but not
applied, so `%CaseSensitive%` becomes `True` or `False`.
