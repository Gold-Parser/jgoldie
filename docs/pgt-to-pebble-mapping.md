# GOLD program templates (`.pgt`) to Pebble: the mapping

`jgoldie pgt2pebble` turns a GOLD program template into a [Pebble](https://pebbletemplates.io/) template that produces
the same output when it is rendered with `jgoldie pebble`:

```
jgoldie pgt2pebble templates/C-Sharp_-_Calitha.pgt -o Calitha.peb
jgoldie pebble Calitha.peb lang/calc.cgt -o Calc.cs
```

The conversion is done by `PgtToPebbleConverter`; the variables the result reads are built by `PebbleModel`, and the
filters and functions it calls are added by `GoldieExtension` (all in `com.github.rnapoles.jgoldie.pebble`).

## How the conversion works

| Idea | What it means |
|---|---|
| Variables are resolved at conversion time | In a `.pgt`, what `%Index%` means depends on the block it is in. The converter works that out, so the Pebble template contains plain expressions such as `{{ rule.index }}`. |
| Every looping block becomes a `for` loop | The loop variable is named after the block (`symbol`, `rule`, `ruleSymbol`, `charSet`, `codePoint`, `dfaState`, `dfaEdge`, `lalrState`, `lalrAction`). |
| Scopes nest | A variable of an enclosing block can be used in a nested one: `%Index%` inside `##RULE-SYMBOLS` is the index of the rule, because the innermost block that defines a name wins. |
| Identifiers keep their settings | `%ID%` becomes a lookup in the result of `identifiers(...)`, called with the settings that apply where it is used. |
| Header fields become comments | They are kept as `{# @name: value #}` lines that Pebble ignores. |
| Text stays text | Only what is needed to keep Pebble from reading it as markup is changed. |

## Header tags

| `.pgt` | Pebble |
|---|---|
| `##TEMPLATE-NAME x` | `{# @template-name: x #}` |
| `##LANGUAGE x` | `{# @language: x #}` |
| `##ENGINE-NAME x` | `{# @engine-name: x #}` |
| `##SYSTEM-VERSION x` | `{# @system-version: x #}` |
| `##AUTHOR x` | `{# @author: x #}` |
| `##FILE-EXTENSION x` | `{# @file-extension: x #}` |
| `##NOTES` ... `##END-NOTES` | one `{# @notes: line #}` per line of the notes |

Empty fields are left out. A `#}` inside a value is written `# }`, so it cannot close the comment early. The lines are
at the very start of the file; `PebbleTemplateSource` reads them back (and strips them) when the template is used.

## Settings

A setting changes how the output after it (or inside the block it is written in) is produced. The converter tracks
them while it walks the template; they appear in the result only as arguments of `identifiers(...)`, `join(...)`,
`rangeList(...)` and `loop.last ? ... : ...`.

| `.pgt` setting | Effect in the Pebble template |
|---|---|
| `##ID-CASE` | 1st argument of `identifiers`: `ProperCase` (also `Propercase`, `Pascalcase`), `Camelcase`, `Uppercase`, `Lowercase`, or `None` for any other value |
| `##ID-SEPARATOR` | 2nd argument of `identifiers` |
| `##ID-SYMBOL-PREFIX` | 3rd argument of `identifiers` |
| `##ID-RULE-PREFIX` | 4th argument of `identifiers` |
| `##ID-USE-RULE-BODY` | 5th argument of `identifiers`, written (as `false`) only when it is `False` |
| `##DELIMITER` | the text of `%Delimiter%`, the separator of `%Chars.List%` and the 3rd argument of `rangeList` |
| `##RANGE-CHARS` | 2nd argument of `rangeList` |
| `##TRUE-VALUE`, `##FALSE-VALUE`, `##UNSET-VALUE` | read by the parser but not used by the converter: `%CaseSensitive%` is always `'True'` or `'False'`, and an unset parameter is written as it is |

Defaults, as in the format's examples: `ProperCase`, separator `_`, prefixes `Symbol` and `Rule`, no delimiter,
range characters `..`, rule bodies used in identifiers.

A setting written between blocks, at the top level, applies to everything after it. A setting written inside a block
applies to the whole of that block (wherever in it the line is), and to the blocks inside it. A setting value is written as a Pebble
string; one that has a backslash, or both kinds of quote, cannot be, and the conversion stops with an error.

### Identifier variables

Different settings give different identifiers, so for every distinct combination of `ID-CASE`, `ID-SEPARATOR`,
`ID-SYMBOL-PREFIX`, `ID-RULE-PREFIX` and `ID-USE-RULE-BODY` that the template uses, the converter writes one
`set` line at the top, after the header comments, and names the variables `ids`, `ids2`, `ids3`, and so on:

```
{% set ids = identifiers('Uppercase', '_', 'SYMBOL_', 'RULE_') %}
```

Each holds `symbols`, `symbolsPadded`, `rules` and `rulesPadded`, lists indexed like the model's `symbols` and `rules`.

## Blocks

| `.pgt` block | Pebble | Loop variable | May be inside |
|---|---|---|---|
| `##PARAMETERS` | none: the body is written once | | top level |
| `##SYMBOL-TABLE` | none: the body is written once | | top level |
| `##SYMBOLS` | `{% for symbol in symbols %}` | `symbol` | top level, `##SYMBOL-TABLE` |
| `##RULE-TABLE` | none: the body is written once | | top level |
| `##RULES` | `{% for rule in rules %}` | `rule` | top level, `##RULE-TABLE` |
| `##RULE-SYMBOLS` | `{% for ruleSymbol in rule.symbolIndices %}` | `ruleSymbol` | `##RULES` |
| `##CHAR-SET-TABLE` | none: the body is written once | | top level |
| `##CHAR-SETS` | `{% for charSet in charSets %}` | `charSet` | top level, `##CHAR-SET-TABLE` |
| `##CHARS` | `{% for codePoint in charSet.chars %}` | `codePoint` | `##CHAR-SETS` |
| `##DFA-TABLE` | none: the body is written once | | top level |
| `##DFA-STATES` | `{% for dfaState in dfa.states %}` | `dfaState` | top level, `##DFA-TABLE` |
| `##DFA-EDGES` | `{% for dfaEdge in dfaState.edges %}` | `dfaEdge` | `##DFA-STATES` |
| `##LALR-TABLE` | none: the body is written once | | top level |
| `##LALR-STATES` | `{% for lalrState in lalr.states %}` | `lalrState` | top level, `##LALR-TABLE` |
| `##LALR-ACTIONS` | `{% for lalrAction in lalrState.actions %}` | `lalrAction` | `##LALR-STATES` |

Every loop ends with `{% endfor %}`.

## Variables

Names are not case sensitive. `%Name%` is replaced by the expression in the second column.

### `##PARAMETERS`

| `.pgt` | Pebble |
|---|---|
| `%Name%`, `%Version%`, `%Author%`, `%About%` | `{{ grammar.name }}`, `grammar.version`, `grammar.author`, `grammar.about` |
| `%Name.XML%`, `%Version.XML%`, `%Author.XML%`, `%About.XML%` | `grammar.nameXml`, `grammar.versionXml`, `grammar.authorXml`, `grammar.aboutXml` |
| `%Name.Java%`, `%Version.Java%`, `%Author.Java%`, `%About.Java%` | `grammar.name \| EscapeJava` (and likewise) |
| `%CaseSensitive%` | `grammar.caseSensitive ? 'True' : 'False'` |
| `%StartSymbol%` | `grammar.startSymbol` |
| `%OutputFile%` | `output.file` |
| `%OutputFileBase%` | `output.fileBase` |
| `%OutputFilePath%` | `output.filePath` |
| `%OutputPath%` | `output.path` |

### `##SYMBOL-TABLE`, `##RULE-TABLE`, `##CHAR-SET-TABLE`, `##DFA-TABLE`, `##LALR-TABLE`

| `.pgt` | Pebble | Blocks |
|---|---|---|
| `%Count%` | `symbols \| length` | `##SYMBOL-TABLE` |
| `%Count%` | `rules \| length` | `##RULE-TABLE` |
| `%Count%` | `charSets \| length` | `##CHAR-SET-TABLE` |
| `%Count%` | `dfa.states \| length` | `##DFA-TABLE` |
| `%Count%` | `lalr.states \| length` | `##LALR-TABLE` |
| `%InitialState%` | `dfa.initialState` | `##DFA-TABLE` |
| `%InitialState%` | `lalr.initialState` | `##LALR-TABLE` |

### `##SYMBOLS`

| `.pgt` | Pebble |
|---|---|
| `%Count%` | `symbols \| length` |
| `%Index%`, `%Value%` | `symbol.index` |
| `%Value.Padded%` | `symbol.indexPadded` |
| `%ID%` | `ids.symbols[symbol.index]` |
| `%ID.Padded%` | `ids.symbolsPadded[symbol.index]` |
| `%Kind%` | `symbol.kind` |
| `%Name%`, `%Name.XML%`, `%Name.Java%` | `symbol.name`, `symbol.nameXml`, `symbol.name \| EscapeJava` |
| `%Description%`, `%Description.XML%`, `%Description.Java%` | `symbol.description`, `symbol.descriptionXml`, `symbol.description \| EscapeJava` |
| `%Delimiter%` | `loop.last ? '<spaces>' : '<delimiter>'` |

### `##RULES`

| `.pgt` | Pebble |
|---|---|
| `%Count%` | `rules \| length` |
| `%Index%`, `%Value%` | `rule.index` |
| `%Value.Padded%` | `rule.indexPadded` |
| `%ID%` | `ids.rules[rule.index]` |
| `%ID.Padded%` | `ids.rulesPadded[rule.index]` |
| `%NonterminalIndex%` | `rule.nonterminalIndex` |
| `%SymbolCount%` | `rule.symbolCount` |
| `%Description%`, `%Description.XML%`, `%Description.Java%` | `rule.description`, `rule.descriptionXml`, `rule.description \| EscapeJava` |
| `%Delimiter%` | `loop.last ? '<spaces>' : '<delimiter>'` |

### `##RULE-SYMBOLS`

| `.pgt` | Pebble |
|---|---|
| `%SymbolIndex%` | `ruleSymbol` |
| `%Delimiter%` | `loop.last ? '<spaces>' : '<delimiter>'` |

### `##CHAR-SETS` and `##CHARS`

| `.pgt` | Pebble | Block |
|---|---|---|
| `%Count%` | `charSets \| length` | `##CHAR-SETS` |
| `%Index%` | `charSet.index` | `##CHAR-SETS` |
| `%CharCount%` | `charSet.count` | `##CHAR-SETS` |
| `%Chars.List%` | `charSet.chars \| join('<delimiter> ')` | `##CHAR-SETS` |
| `%Chars.RangeList%` | `rangeList(charSet.index, '<range chars>', '<delimiter>')` | `##CHAR-SETS` |
| `%Chars.XML%` | `charSet.xml` | `##CHAR-SETS` |
| `%UnicodeIndex%` | `codePoint` | `##CHARS` |
| `%Delimiter%` | `loop.last ? '<spaces>' : '<delimiter>'` | both |

### `##DFA-STATES` and `##DFA-EDGES`

| `.pgt` | Pebble | Block |
|---|---|---|
| `%Count%` | `dfa.states \| length` | `##DFA-STATES` |
| `%InitialState%` | `dfa.initialState` | `##DFA-STATES` |
| `%Index%` | `dfaState.index` | `##DFA-STATES` |
| `%AcceptIndex%` | `dfaState.acceptIndex` (`-1` if the state does not accept) | `##DFA-STATES` |
| `%EdgeCount%` | `dfaState.edgeCount` | `##DFA-STATES` |
| `%CharSetIndex%` | `dfaEdge.charSetIndex` | `##DFA-EDGES` |
| `%Target%` | `dfaEdge.target` | `##DFA-EDGES` |
| `%Delimiter%` | `loop.last ? '<spaces>' : '<delimiter>'` | both |

### `##LALR-STATES` and `##LALR-ACTIONS`

| `.pgt` | Pebble | Block |
|---|---|---|
| `%Count%` | `lalr.states \| length` | `##LALR-STATES` |
| `%InitialState%` | `lalr.initialState` | `##LALR-STATES` |
| `%Index%` | `lalrState.index` | `##LALR-STATES` |
| `%ActionCount%` | `lalrState.actionCount` | `##LALR-STATES` |
| `%Action%` | `lalrAction.action` | `##LALR-ACTIONS` |
| `%Action.Name%` | `lalrAction.actionName` | `##LALR-ACTIONS` |
| `%SymbolIndex%` | `lalrAction.symbolIndex` | `##LALR-ACTIONS` |
| `%Value%` | `lalrAction.value` | `##LALR-ACTIONS` |
| `%Delimiter%` | `loop.last ? '<spaces>' : '<delimiter>'` | both |

### `%Delimiter%`

It exists in the blocks that loop. On every pass but the last it is the `##DELIMITER` text; on the last it is as many
spaces, so that columns stay aligned. When the delimiter is empty, `%Delimiter%` produces nothing.

## Text

| `.pgt` | Pebble |
|---|---|
| `%%` | `%` |
| `%Name%` that is not a variable of the enclosing blocks | left exactly as written |
| a `{` followed by `{`, `%` or `#` | `{{ '{' }}` followed by the rest, so Pebble does not read it as a tag |
| a line break right after a tag or expression | `{{ "<line feed>" }}` (an expression that holds a line feed) |

Pebble removes one line break directly after a tag (`{% ... %}` or `{{ ... }}`), which a `.pgt` never does. The
converter therefore writes tags straight against the text around them, and where a line break would follow a tag it
writes it as an expression instead. In the output of `jgoldie pgt2pebble` these `{{ "` newline `" }}` pieces are
deliberate, and a template edited by hand should keep them. Pebble does not process escapes such as `\n` in strings,
which is why the expression holds a real line feed.

## Functions and filters used by converted templates

| Name | Kind | What it does |
|---|---|---|
| `identifiers(idCase, separator, symbolPrefix, rulePrefix[, useRuleBody])` | function | the identifiers a `.pgt` would generate; see above |
| `rangeList(charSetIndex, rangeChars, delimiter)` | function | the characters of a set as numbers, runs written `first..last` |
| `EscapeJava` | filter | makes text safe inside a Java string literal or comment |
| `ProperCase`, `Uppercase`, `Lowercase`, `PascalCase`, `CamelCase`, `KebabCase`, `KebabUpperCase`, `SnakeCase`, `SnakeUpperCase` | filters | re-capitalise text; not produced by the converter, available to templates written by hand |

## The model

```
grammar     name nameXml version versionXml author authorXml about aboutXml caseSensitive startSymbol
            startSymbolName filename
output      file fileBase filePath path                      (empty unless an output file was given)
symbols[]   index indexPadded kind kindName name nameXml description descriptionXml id idPadded words
rules[]     index indexPadded nonterminalIndex nonterminal symbolCount symbolIndices description
            descriptionXml id idPadded words
charSets[]  index count chars[] ranges[]{start end} xml
dfa         initialState  states[]{index acceptIndex edgeCount edges[]{charSetIndex target}}
lalr        initialState  states[]{index actionCount actions[]{action actionName symbolIndex value}}
```

`kindName`, `nonterminal`, `words`, `ranges` and the `id` and `idPadded` of symbols and rules are not read by
converted templates (they use `identifiers(...)`, which honours the settings in effect), but are there for templates
written by hand.

## Examples

A `.pgt` template:

```
##TEMPLATE-NAME Java - Constants
##LANGUAGE Java
##FILE-EXTENSION java
##ID-CASE UpperCase
##ID-SEPARATOR _
##ID-SYMBOL-PREFIX SYMBOL_
##ID-RULE-PREFIX RULE_

##PARAMETERS
// %Name% %Version% %CaseSensitive%
##END-PARAMETERS
public interface Constants {
##SYMBOLS
    int %ID.Padded% = %Value.Padded%; // %Description%
##END-SYMBOLS
}
```

becomes (`<LF>` stands for a real line feed):

```
{# @template-name: Java - Constants #}
{# @language: Java #}
{# @file-extension: java #}
{% set ids = identifiers('Uppercase', '_', 'SYMBOL_', 'RULE_') %}{{ "<LF>" }}// {{ grammar.name }} {{ grammar.version }} {{ grammar.caseSensitive ? 'True' : 'False' }}{{ "<LF>" }}public interface Constants {
{% for symbol in symbols %}    int {{ ids.symbolsPadded[symbol.index] }} = {{ symbol.indexPadded }}; // {{ symbol.description }}{{ "<LF>" }}{% endfor %}}
```

Nested blocks, delimiters, a literal percent sign and text that looks like Pebble markup:

```
##RULES
##DELIMITER ,
{ %Index%, %SymbolCount%, new int[] {
##RULE-SYMBOLS
##DELIMITER ,
%SymbolIndex%%Delimiter%
##END-RULE-SYMBOLS
} }
##END-RULES
100%% sure, %Unknown% stays, {{ x }}
```

becomes

```
{% for rule in rules %}{ {{ rule.index }}, {{ rule.symbolCount }}, new int[] {
{% for ruleSymbol in rule.symbolIndices %}{{ ruleSymbol }}{{ loop.last ? ' ' : ',' }}{{ "<LF>" }}{% endfor %}} }
{% endfor %}100% sure, %Unknown% stays, {{ '{' }}{ x }}
```
