# Pebble templates

`jgoldie skeleton` generates code by rendering a [Pebble](https://pebbletemplates.io/) template with the tables of a
compiled grammar. It does what a GOLD program template (`.pgt`) does, with a real template language: loops,
conditions, variables, filters and functions, and no limit on how the tables are combined.

```
jgoldie skeleton lang/calc.cgt constants.peb -o Calc.java      # a compiled grammar
jgoldie skeleton lang/calc.grm constants.peb -o Calc.java      # a .grm is compiled first
jgoldie skeleton --info constants.peb                          # show the template's description only
jgoldie pgt2pebble templates/C_-_Constants_Only.pgt          # convert a .pgt into a Pebble template
```

By convention a Pebble template has the extension `.peb`. Its text is rendered once with the [model](#the-model) of
the grammar, and the result is saved as `-o` says (default: the grammar's name plus the template's `file-extension`
directive, or `txt`).

## Options of `jgoldie skeleton`

| Option | Meaning |
|---|---|
| `-o, --output <file>` | Output file; missing folders are created |
| `--eol <lf\|crlf\|platform>` | Line endings of the generated file; every line ending the template produces is replaced (default: platform) |
| `--charset <name>` | Encoding of the generated file (default: UTF-8) |
| `--id-case <case>` | Capitalisation of the identifiers in the model's `id` variables: `ProperCase` (default), `Camelcase`, `Uppercase`, `Lowercase` or `None` |
| `--id-separator <text>` | Separator between the words of an identifier (default `_`) |
| `--symbol-prefix <text>` | Prefix of symbol identifiers (default `Symbol`) |
| `--rule-prefix <text>` | Prefix of rule identifiers (default `Rule`) |
| `--no-rule-body` | Rule identifiers use only the rule's head, not the terminals of its body |
| `--lenient` | An unknown variable produces nothing instead of an error |
| `--info` | Show the template's directives instead of generating anything |
| `--list`, `--templates-dir`, `--language`, `--engine`, `--system-version`, `--file`, `--markdown` | List the templates of a directory; see `jgoldie skeleton --help` |

By default a template that mentions a variable that does not exist **fails**, so a typo such as `symbol.nam` is
reported instead of silently producing an empty string `--lenient` turns that off.

## The shape of a template

A Pebble template is text with three kinds of markup:

| Markup | Use |
|---|---|
| `{{ expression }}` | writes the value of an expression |
| `{% statement %}` | `for`, `if`, `set` and so on |
| `{# comment #}` | ignored |

Everything else is copied as it is. HTML escaping is switched off, because the output is code.

### Directives

The descriptive fields of a `.pgt` header are kept as comments at the very **start** of the file, one per line, in
the form `{# @name: value #}`. Pebble ignores them; Goldie reads (and removes) them before rendering.

```
{# @template-name: Java - Constants #}
{# @language: Java #}
{# @engine-name: Any engine #}
{# @system-version: 5.0 #}
{# @author: Your name #}
{# @file-extension: java #}
{# @notes: One line of notes per directive; repeat it for more lines. #}
```

| Directive | Use |
|---|---|
| `template-name`, `language`, `engine-name`, `system-version`, `author` | informative; shown by `--info` |
| `file-extension` | the extension of the generated file when `-o` is not given (a leading dot is ignored) |
| `notes` | may be repeated, one line each |

Reading stops at the first line that is not a directive, so they must come first. An unknown name is ignored with a
warning.

### The parts of Pebble you will use most

| Need | Write |
|---|---|
| Loop | `{% for symbol in symbols %}` ... `{% endfor %}` |
| Position in a loop | `loop.index` (from 0), `loop.first`, `loop.last`, `loop.length` |
| Condition | `{% if symbol.kindName == 'Terminal' %}` ... `{% elseif ... %}` ... `{% else %}` ... `{% endif %}` |
| Test | `==`, `!=`, `<`, `>`, `and`, `or`, `not` |
| Choose a value | `{{ loop.last ? ';' : ',' }}` |
| Variable | `{% set count = symbols \| length %}` |
| Join text | `{{ 'Symbol_' ~ symbol.name }}` |
| Filter | `{{ symbol.name \| PascalCase }}`, `{{ items \| join(', ') }}`, `{{ list \| length }}` |
| List item | `{{ symbols[3].name }}`, `{{ symbols[index].name }}` |
| Counting loop | `{% for i in 0..9 %}` |

See the [Pebble documentation](https://pebbletemplates.io/wiki/) for everything else.

## The model

These variables are available everywhere in a template. All values are plain text, numbers, booleans, lists and maps.

```
grammar     name nameXml version versionXml author authorXml about aboutXml caseSensitive startSymbol
            startSymbolName filename
output      file fileBase filePath path
symbols[]   index indexPadded kind kindName name nameXml description descriptionXml id idPadded words
rules[]     index indexPadded nonterminalIndex nonterminal symbolCount symbolIndices description
            descriptionXml id idPadded words
charSets[]  index count chars[] ranges[]{start end} xml
dfa         initialState  states[]{index acceptIndex edgeCount edges[]{charSetIndex target}}
lalr        initialState  states[]{index actionCount actions[]{action actionName symbolIndex value}}
```

### `grammar`

| Variable | Value |
|---|---|
| `name`, `version`, `author`, `about` | the grammar's parameters |
| `nameXml`, `versionXml`, `authorXml`, `aboutXml` | the same, escaped for XML |
| `caseSensitive` | `true` or `false` (a boolean: write `{{ grammar.caseSensitive ? 'True' : 'False' }}` for text) |
| `startSymbol` | the index of the start symbol in `symbols` |
| `startSymbolName` | its name |
| `filename` | the grammar file's name |

### `output`

The file being generated, so a template can name the class after it. All are empty when the template is rendered
without a file.

| Variable | For `src/gen/Calc.java` |
|---|---|
| `file` | `Calc.java` |
| `fileBase` | `Calc` |
| `filePath` | `src/gen/Calc.java` |
| `path` | `src/gen/` (with a trailing separator) |

### `symbols`

A list, indexed by symbol index.

| Variable | Value | `<Add Exp>` | `'+'` |
|---|---|---|---|
| `index` | position in the table | `10` | `8` |
| `indexPadded` | `index` padded on the left to the width of the largest index | | |
| `kind` | number: 0 non-terminal, 1 terminal, 2 whitespace, 3 end of file, 4 comment start, 5 comment end, 6 comment line, 7 error | `0` | `1` |
| `kindName` | `NonTerminal`, `Terminal`, `Whitespace`, `EOF`, `CommentStart`, `CommentEnd`, `CommentLine`, `Error` | `NonTerminal` | `Terminal` |
| `name` | the name without the angle brackets | `Add Exp` | `+` |
| `description` | the symbol as it is written in a grammar | `<Add Exp>` | `'+'` |
| `nameXml`, `descriptionXml` | the same, escaped for XML | | |
| `id` | a generated identifier (see [Identifiers](#identifiers)) | `Symbol_Add_Exp` | `Symbol_Plus` |
| `idPadded` | `id` padded on the right to the longest identifier | | |
| `words` | the words `id` is made of, before capitalisation | `Add`, `Exp` | `Plus` |

### `rules`

A list, indexed by rule index.

| Variable | Value |
|---|---|
| `index`, `indexPadded` | as for symbols |
| `nonterminalIndex` | the index (in `symbols`) of the rule's head |
| `nonterminal` | the head's name |
| `symbolCount` | number of symbols in the body |
| `symbolIndices` | the indices (in `symbols`) of the body, in order |
| `description` | the rule as it is written in a grammar, `<Add Exp> ::= <Add Exp> '+' <Mult Exp>` |
| `descriptionXml` | the same, escaped for XML |
| `id`, `idPadded` | a generated identifier, as for symbols; by default it contains the terminals of the body |
| `words` | the words of the head followed by those of the body's terminals |

### `charSets`

| Variable | Value |
|---|---|
| `index` | position in the table |
| `count` | number of characters |
| `chars` | the characters as numbers (code points), in ascending order |
| `ranges` | the same as runs, each a map `{start, end}`; a single character has `start == end` |
| `xml` | the characters themselves, escaped for XML |

### `dfa` (the lexer)

| Variable | Value |
|---|---|
| `initialState` | the index of the first state |
| `states` | a list of states |
| `states[].index` | position in the list |
| `states[].acceptIndex` | the symbol the state accepts, or `-1` if it accepts none |
| `states[].edgeCount` | number of edges |
| `states[].edges` | a list of `{charSetIndex, target}`: on a character of that set, go to state `target` |

### `lalr` (the parser)

| Variable | Value |
|---|---|
| `initialState` | the index of the first state |
| `states` | a list of states |
| `states[].index`, `actionCount` | position in the list, number of actions |
| `states[].actions` | a list of `{action, actionName, symbolIndex, value}` |

| `action` | `actionName` | `value` is |
|---|---|---|
| 1 | `Shift` | the state to go to |
| 2 | `Reduce Rule` | the rule to reduce by |
| 3 | `Goto` | the state to go to |
| 4 | `Accept` | not used |

## Filters and functions

### Filters

Each re-capitalises text. Where a filter splits text into words, a word is a run of letters and digits, split further
where the capitalisation changes (`addExp` is `add`, `Exp`); text that is only punctuation, like the terminal `+`, is
turned into a word that names it (`Plus`).

| Filter | `Add Exp` | `XMLParser` | `--` |
|---|---|---|---|
| `ProperCase` | `Add Exp` | `Xmlparser` | `--` |
| `Uppercase` | `ADD EXP` | `XMLPARSER` | `--` |
| `Lowercase` | `add exp` | `xmlparser` | `--` |
| `PascalCase` | `AddExp` | `XmlParser` | `Minusminus` |
| `CamelCase` | `addExp` | `xmlParser` | `minusminus` |
| `KebabCase` | `add-exp` | `xml-parser` | `minusminus` |
| `KebabUpperCase` | `ADD-EXP` | `XML-PARSER` | `MINUSMINUS` |
| `SnakeCase` | `add_exp` | `xml_parser` | `minusminus` |
| `SnakeUpperCase` | `ADD_EXP` | `XML_PARSER` | `MINUSMINUS` |

`EscapeJava` makes text safe inside a Java string literal or comment (`"` becomes `\"`, a line break `\n`, and so
on). It is not limited to Java: C-like languages read the same escapes.

Pebble's own filters (`upper`, `lower`, `join`, `length`, `default`, `replace`, `trim`, and others) are available too.

### `identifiers(idCase, separator, symbolPrefix, rulePrefix[, useRuleBody])`

Returns the identifiers a `.pgt` template would generate with those settings:

| Field | Value |
|---|---|
| `symbols` | a list of identifiers, indexed like `symbols` |
| `symbolsPadded` | the same, padded on the right to the longest |
| `rules`, `rulesPadded` | the same for rules |

```
{% set ids = identifiers('Uppercase', '_', 'SYMBOL', 'RULE') %}
{% for symbol in symbols %}
int {{ ids.symbolsPadded[symbol.index] }} = {{ symbol.index }};
{% endfor %}
```

`idCase` is `ProperCase` (also `Proper`, `Propercase`, `Pascalcase`), `Camelcase`, `Uppercase`, `Lowercase`, or
`None`, which keeps the capitalisation of the grammar; any other value is read as `None`. `useRuleBody` is `false`
to leave the terminals of a rule's body out of its identifier; omit it (or write anything else) for the default.
The four first arguments are required.

### `rangeList(charSetIndex, rangeChars, delimiter)`

The characters of a set as numbers, with runs of consecutive characters written `first..last`:
`rangeList(3, '-', ',')` gives `9-13, 32, 160`.

## Identifiers

An identifier is built from the words of a name, joined by the separator, with the symbol or rule prefix in front.
There are two ways to get one:

| Way | Settings come from |
|---|---|
| `symbol.id`, `rule.id` (and `idPadded`) | the command line: `--id-case`, `--id-separator`, `--symbol-prefix`, `--rule-prefix`, `--no-rule-body` |
| `identifiers(...)` | the arguments of the call |

Use `identifiers(...)` when the template should decide, and when it needs more than one style (for example constants
in `Uppercase` and a table of names in `Camelcase`): call it once per style and keep each result with `set`.

## Write a template

### 1. Constants

```
{# @template-name: Java - Constants #}
{# @language: Java #}
{# @file-extension: java #}
{% set ids = identifiers('Uppercase', '_', 'SYMBOL', 'RULE') %}
// Generated from {{ grammar.name }} {{ grammar.version }}
public interface {{ output.fileBase }} {
{% for symbol in symbols %}
    int {{ ids.symbolsPadded[symbol.index] }} = {{ symbol.indexPadded }}; // {{ symbol.description }}

{% endfor %}
}
```

The empty line after the line that ends with `}}` is deliberate; see [Things to watch](#things-to-watch).

```
jgoldie skeleton lang/calc.cgt constants.peb -o Constants.java
```

The class is named after the output file, so the file and the class always agree.

### 2. Separators: `loop.last`

```
public enum {{ output.fileBase }} {
{% for symbol in symbols %}
    {{ ids.symbols[symbol.index] }}({{ symbol.index }}, "{{ symbol.name | EscapeJava }}"){{ loop.last ? ';' : ',' }}

{% endfor %}
}
```

`loop.last ? ';' : ','` replaces the `%Delimiter%` of a `.pgt`. Write the last entry differently, or add text only
between entries, with `loop.first` and `loop.last`.

### 3. Look things up: the symbols of a rule

A rule holds symbol indices; the symbols are in `symbols`:

```
{% for rule in rules %}
{{ rule.nonterminal }} ->{% for index in rule.symbolIndices %} {{ symbols[index].name }}{% endfor %}

{% endfor %}
```

Every non-terminal and its rules, as plain text: `Add Exp -> Add Exp + Mult Exp`.

### 4. Choose with `if`

```
{% for symbol in symbols %}
{% if symbol.kindName == 'Terminal' %}
terminal    {{ symbol.index }} {{ symbol.description }}

{% elseif symbol.kindName == 'NonTerminal' %}
nonterminal {{ symbol.index }} {{ symbol.description }}

{% endif %}
{% endfor %}
```

Symbols of the other kinds (end of file, whitespace, error, comments) produce nothing.

### 5. Tables for an engine

The lexer and the parser, as the arrays an engine reads:

```
static final int[][] DFA_EDGES = {
{% for state in dfa.states %}
    { {% for edge in state.edges %}{{ edge.charSetIndex }}, {{ edge.target }}{{ loop.last ? '' : ', ' }}{% endfor %} }{{ loop.last ? '' : ',' }}

{% endfor %}
};

static final int[] DFA_ACCEPT = { {% for state in dfa.states %}{{ state.acceptIndex }}{{ loop.last ? '' : ', ' }}{% endfor %} };
```

A parser table is the same idea with `lalr.states` and `state.actions`; use `action.action` for the kind of action
and `action.value` for its target. Character sets are lists of numbers:

```
{% for set in charSets %}
// set {{ set.index }}: {{ set.count }} character(s)
static final int[] SET_{{ set.index }} = { {{ set.chars | join(', ') }} };
{% endfor %}
```

or, shorter, with ranges: `{{ rangeList(set.index, '..', ',') }}`.

## Things to watch

| Problem | What happens, and what to do |
|---|---|
| A line break right after `%}` or `}}` | Pebble drops one line break there. A line that ends with `{{ ... }}` loses its break and runs into the next line. Put an empty line after it (the first break is dropped, the second kept), end the line with some text, or write the break as an expression that holds a real line feed: `{{ "` followed by a line break and `" }}` (`\n` is not an escape in a Pebble string). `jgoldie pgt2pebble` writes its templates the last way. |
| A `{{`, `{%` or `{#` that must appear in the output | Pebble would read it as markup. Write `{{ '{' }}` for the first brace: `{{ '{' }}{ x }}` gives `{{ x }}`. |
| A single `{` or `}` | Is plain text. `{ {{ rule.index }} }` needs the spaces between the braces, or Pebble reads `{{{`. |
| `symbol.id` not the style you want | It follows the command line options. Use `identifiers(...)` to fix the style in the template. |
| An unknown variable | An error naming it, unless `--lenient` is given. |
| `symbol.indexPadded` is text | Pad for alignment; use `symbol.index` when you do arithmetic or compare. |
| Line endings | The template may have any; the output gets `--eol`'s. |
| A template that stops with an error | The message starts with `Pebble template '<file>':` and carries Pebble's own line number. |

## Converting a `.pgt`

`jgoldie pgt2pebble` turns a GOLD program template into a Pebble template that gives the same output, and is a good
way to learn: convert one that you know and read the result. How each tag and variable is translated is in
[pgt-to-pebble-mapping.md](pgt-to-pebble-mapping.md); the `.pgt` format itself is shown by the samples in
[`lang/samples/templates`](../lang/samples/templates).
