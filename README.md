# Goldie for Java

A Java 21 port of [Goldie](http://www.semitwist.com/goldie), the GOLD Parser engine originally written in D.
It loads grammars compiled by GOLD Parser Builder (`.cgt` files), tokenizes source text with the grammar's DFA,
parses it with its LALR tables, and gives you a parse tree. It also includes a **grammar compiler** that turns
`.grm` grammar definitions into those tables, so GOLD Parser Builder is not required, and a **program template**
engine that turns a grammar into source code (constants, tables, parser skeletons) from GOLD `.pgt` templates.

```java
GoldEngine engine = GoldEngine.fromCgt(Path.of("lang/calc.cgt"));
ParseResult result = engine.parse("(1 + 2) * 3");
Token root = result.root();                 // <Add Exp>
System.out.println(root);                   // (1+2)*3
```

## Build, test, run

```
mvn verify                                   # compiles, runs the tests, builds target/jgoldie-<version>.jar and the language server target/jgoldie-<version>-lsp.jar
java -jar target/jgoldie-1.0.jar --help
java -jar target/jgoldie-1.0.jar parse lang/valid_sample2.calc -p
java -jar target/jgoldie-1.0.jar dumpcgt lang/calc.cgt
java -jar target/jgoldie-1.0.jar inspect-cgt lang/calc.cgt          # every record as a tree
java -jar target/jgoldie-1.0.jar cgt2grm lang/calc.cgt -o -         # rebuild the .grm from a .cgt
java -jar target/jgoldie-1.0.jar lex lang/calc.grm --text "1 + 2"      # list tokens with positions, no parsing
java -jar target/jgoldie-1.0.jar parse tests/ --lang lang/calc.grm   # a folder: PASS/FAIL per file
java -jar target/jgoldie-1.0.jar parse x.calc --lang lang/calc.grm --watch   # re-run on every save (Ctrl+C stops)
java -jar target/jgoldie-1.0.jar lex lang/calc.grm --text "1 + 2" --watch    # re-lex when the grammar is saved
java -jar target/jgoldie-1.0.jar lint lang/calc.grm                 # likely mistakes in a grammar
echo "(1+2)*3" | java -jar target/jgoldie-1.0.jar calc
java -jar target/jgoldie-1.0.jar generic-parse lang/valid_sample2.calc lang/calc.cgt
```

Compile a grammar yourself and use it immediately:

```java
Language language = new GrammarCompiler().compileFile(Path.of("lang/calc.grm")).language();
GoldEngine engine = GoldEngine.of(language);
CgtWriter.save(language, Path.of("calc.cgt"));      // optional: write a .cgt for other GOLD engines
```

```
java -jar target/jgoldie-1.0.jar grmc lang/calc.grm -o calc.cgt -v      # --gold, --minimize, --report, --dot, --dot-tree also available
```

Tools look for languages in `./lang` (override with `--lang-dir` or `-Dgoldie.lang.dir=...`).
Tests run from the project root because they read `lang/`.

## Layout

| Package | Responsibility |
|---|---|
| `goldie` | `GoldEngine` (facade), `ParseResult`, `LanguageLoader` |
| `goldie.model` | Immutable language data: `Language` (+`Builder`), `Symbol`, `Rule`, `CharSet`, DFA/LALR tables, `LanguageValidator` |
| `goldie.cgt` | CGT binary format: `CgtReader`, `CgtWriter`, `LanguageAssembler`, `CgtLanguageLoader` |
| `goldie.lexer` | `Lexer` interface, `DfaLexer`, `LineIndex`, `LexResult`, `LexError` |
| `goldie.parser` | `Parser` interface, `LalrParser`, per-action handlers, `ParserSession`, `SignificantTokenStream` |
| `goldie.token` | `Token` tree (`TerminalToken`, `NonTerminalToken`), `TokenVisitor`, `TokenTraversal`, `TokenFactory`, `ParseTreeQuery` |
| `goldie.io` | `SourceReader` (UTF-8/UTF-16 with BOM detection, strict validation) |
| `goldie.exception` | `GoldieException` hierarchy (all unchecked) |
| `goldie.grmc` | Grammar compiler facade: `GrammarCompiler`, `CompilerOptions`, `CompilationResult`, `Diagnostics`, `SymbolTables`, `DotWriter` |
| `goldie.grmc.ast` | What a `.grm` file defines: `GrammarModel`, immutable regex AST, `GrammarAstBuilder`, built-in character sets, `NameTable` |
| `goldie.grmc.nfa` / `.dfa` | Regex to NFA (Thompson), case / ANSI `CharacterMapping`s, epsilon closures; subset construction to the lexer DFA |
| `goldie.grmc.lalr` | LR(0) automaton, FIRST/nullable analysis, lookahead derivation, conflict reporting, action table |
| `goldie.template` | `TemplateEngineInterface` (what every template engine implements) and `TemplateEngineRegistry` (finds the engine by template file extension); `.pgt` program templates (and the case styles behind the Pebble filters): `ProgramTemplate` (parse), `PgtTemplateEngine` (expand), block bindings, identifier generation |
| `goldie.pebble` | Pebble templates: `PebbleTemplateEngine`, `PebbleModel` (the variables), `GoldieExtension` (filters and functions), `PgtToPebbleConverter`, `PebbleTemplateSource` |
| `goldie.tools` | CLI: `GoldieCli`, `ParseCommand`, `DumpCgtCommand`, `GrmcCommand`, `GrmcAllCommand`, `SkeletonCommand`, `PgtToPebbleCommand`, `CgtDumper`, tree formatters |
| `goldie.samples` | Calculator and generic-parse samples |

## Design: patterns and principles

| Pattern | Where | Why |
|---|---|---|
| Facade | `GoldEngine` | One object to load, lex and parse; hides the loader/lexer/parser wiring |
| Strategy | `Lexer`, `Parser`, `LanguageLoader`, `TreeFormatter`, `TokenToStringMode`, `LalrActionHandler`, `Calculator` rule evaluators | Swap or extend behaviour without touching callers; the parse loop has no `switch` on action type |
| Composite | `Token` / `TerminalToken` / `NonTerminalToken`; `TreeNode` | Uniform treatment of leaves and inner nodes |
| Visitor | `TokenVisitor` (text rendering, tree conversion) | New operations on tokens without growing `Token` |
| Iterator | `TokenTraversal` (lazy, pruning, `skipChildren()`) | Pre-order walks without building lists |
| Builder | `Language.Builder` | `Language` is immutable but has 15+ parts |
| Factory Method | `TokenFactory` | Lets applications make their own token subclasses |
| Command | `Command`, `GoldieCli` registry | Add a tool by registering one class |
| Facade / pipeline | `GrammarCompiler` | One call runs parse, model building, symbol numbering, DFA and LALR generation |
| Strategy | `CharacterMapping` (case, ANSI), rule-id handler tables in `GrammarAstBuilder` | Mappings and grammar constructs are added without touching the algorithms |
| Composite / value objects | `RegexAst` (sealed `Atom` hierarchy), `NfaFragment` | Immutable regex tree; NFA pieces compose with `serial` / `alternative` |

SOLID in practice: the lexer, parser, loader and writer each have one job; `Language` is pure data (no I/O, no parsing);
new LALR action types, CGT record types, output formats and calculator rules are added by registering an entry rather than editing
a conditional (open/closed); engines depend on the `Lexer`/`Parser` interfaces (dependency inversion); `Language`,
the lexer and parser are immutable or stateless, so one `GoldEngine` can be shared across threads (tested).
Per-run state lives in small private objects (`DfaLexer.Run`, `ParserSession`).

## Mapping from the D version

| D | Java |
|---|---|
| `goldie.base`, `goldie.lang` | `goldie.model` (immutable) |
| `goldie.file` | `goldie.cgt` |
| `goldie.lexer`, `goldie.parser` | `goldie.lexer`, `goldie.parser` |
| `goldie.token` | `goldie.token` |
| `tools/parse`, `tools/dumpcgt`, `tools/inspect-cgt` | `ParseCommand`, `DumpCgtCommand`, `InspectCgtCommand` (logic in `cgt/CgtInspector`) |
| `samples/calculatorDynamic`, `sampleGenericParse` | `goldie.samples` |
| `Token.matches / get / getRequired` | `ParseTreeQuery` (tokens no longer carry a `Language`) |
| `lang.parseCodeX(...)` etc. | `GoldEngine.parse...` |

## Intentional behaviour differences

These are deliberate; please review them.

1. **Line numbers.** The D lexer looked at the *next* character to detect newlines, so the last token before every
   `\n` was given the following line's number (and a wrong column). Lines and columns are now computed from the source
   by `LineIndex`, are **1-based**, and refer to the line where a token *starts*. `\r\n` and lone `\r` count as line breaks.
   I could not run the D original, so this is based on reading its code, not on a side-by-side run.
2. **Comment mode** is likewise taken from where a token starts rather than where it ends.
3. **Positions are UTF-16 offsets**, not UTF-8 byte offsets (a Java `String` has no bytes). A supplementary character counts as 2 columns.
4. **Backtracking** computes the token end from indices; the D code assumed one-byte characters when trimming.
5. **`firstLeaf`/`lastLeaf`** on a subtree with no terminals returns the token itself instead of recursing forever (a stack overflow in D).
   Such tokens have an unknown position (line 0).
6. **`COMPACT_WITH_SPACES`** no longer inserts double spaces for empty children.
7. **Lexing never throws for syntax errors**; it returns a `LexResult` with `errors()`. `GoldEngine.parse` throws `LexException` (which carries the result).
8. **Validation.** Loading a CGT now checks every table index and reports missing entries; the D loader trusted the file.
9. **`TokenTraversal` predicate** keeps the D semantics (a token failing the predicate is neither returned nor entered).
10. `Token.debugInfo` and the D parser's `displayStack` debugging aids were dropped (unused).
11. The JSON/XML layout of `parse` output is my own: the D tool used the external `semitwist.treeout` library, which wasn't in the archive.
    `LexError` printing strips control characters (the D `stripNonPrintable` wasn't available to read).
12. Invalid UTF in a *file* is detected when it is read (with line/column); in a `String`, only unpaired surrogates can be invalid.

## The grammar compiler (`grmc`)

`GrammarCompiler` is a port of the D `goldie.grmc` package (`ast.d`, `process.d`, `fsm.d`, `gendfa.d`, `genlalr.d`).
A `.grm` file is parsed with the bundled `grm.cgt`, collected into a `GrammarModel`, and compiled to an immutable `Language`:
symbols and rules are numbered, each terminal becomes an NFA that is merged and converted to a DFA (subset construction;
like the original, the DFA is not minimised), and the LALR(1) table is generated. Shift/reduce conflicts are resolved as
shift and reduce/reduce conflicts are reported, both as warnings. `Diagnostics` carries warnings and errors with their
source position; errors raise `GrammarCompileException`.

How it was checked: for `calc`, `grm`, `grmp` and `dlex` the compiled DFA and LALR tables are *behaviourally equivalent*
to the GOLD-produced `.cgt` files, in normal and `--gold` mode (`LanguageEquivalence` walks both automata in lockstep, so
numbering and DFA minimisation do not matter). The compiler also compiles its own meta-grammar (`grm.grm`) into a parser that
produces identical trees for every bundled grammar. Symbol numbers are not byte-identical to GOLD's: GOLD sorts symbol names
with a culture-aware comparison (for example `-` before `(`), which the original D tool did not reproduce either.

Optional DFA minimization (`--minimize`, or `CompilerOptions.withMinimizedDfa(true)`; off by default): states of the lexer DFA that cannot be told
apart are merged, using partition refinement (`DfaMinimizer`). The original D compiler left this step unimplemented. It is exact, not approximate: two states
are merged only if they accept the same terminal and agree, for every character, on whether there is a transition and where it leads. This is stricter than
"accepts the same strings" on purpose, because the lexer's error token covers everything consumed before it got stuck, so states that lead nowhere are kept
and error tokens do not move. Results: `tmpl` 13 to 11 states, `grm` 38 to 34, `grmp` 47 to 43, `dlex` 737 to 686 (the GOLD-built `dlex.cgt` has 724); `calc` is already
minimal. The step takes about 30 ms for `dlex`. The saved `.cgt` gets only slightly smaller (about 1% for `dlex`), because the character-set table dominates the
file; the benefit is a smaller table for engines that load it. `--dot` shows the minimized automaton and `-v` reports "(minimized from N)". It combines with `--gold`.

Differences from the D compiler (all deliberate):

1. **Deterministic output.** D iterated hash maps when numbering non-terminals, building the NFA, and ordering DFA inputs and
   lookaheads, so its output order was unspecified. Here non-terminals keep definition order and everything else is sorted.
2. **`{Printable}` ends at `0x7E`** (D used `0x7F`); this is what the GOLD-produced `.cgt` files show.
3. **A terminal defined after its first use in a rule** now takes effect. D treated the definition as a duplicate of the
   implicit literal and ignored it.
4. **Using a non-terminal that is never defined** is a located error. D crashed with a range error.
5. **Nullable-chain lookaheads.** D's FIRST-set iteration stopped when no terminals changed, even if "can derive empty" was still
   propagating, which could lose lookaheads for deep chains of empty rules. The fixpoint here covers both.
6. **Shift/reduce resolution is applied uniformly** while propagating lookaheads (D skipped the check inside a single state).
7. **Set arithmetic works on sets**, so `-` removes every occurrence of a character (D removed only the first of a duplicate).
8. **Speed.** Subset construction groups NFA edges by input in one sorted pass instead of rescanning for every character, and
   state numbering/closure are iterative. `dlex.grm` (737 DFA states) compiles in well under a second; all numbering is safe for
   very deep NFAs (tested with 200,000 states).
9. The error summary puts "N Error(s), M Warning(s)" on its own line.

Known discrepancy: the shipped `tmpl.cgt` contains only `0x9F-0xFF` of the high range of `{ANSI Printable}`, while the D source
(and so this port) defines it to include `0x80-0x9E` as well. I could not tell which one real GOLD uses, so I kept the D source's
definition; `tmpl` therefore matches GOLD's table *sizes* (12 symbols, 8 rules, 13 LALR states) but is not claimed equivalent.

## Program templates (`.pgt`)

GOLD Parser Builder can write a "skeleton program" for a grammar by filling in a program template. `ProgramTemplate` parses
those `.pgt` files and `PgtTemplateEngine` expands them with the tables of any `Language` (loaded from a `.cgt` or compiled from a `.grm`):

```java
ProgramTemplate template = ProgramTemplate.load(Path.of("templates/C-Sharp_-_Calitha.pgt"));
Language language = new GrammarCompiler().compileFile(Path.of("lang/calc.grm")).language();
new PgtTemplateEngine().generateToFile(template, language, Path.of("Calc." + template.header().fileExtension()));
```

```
java -jar target/jgoldie-1.0.jar skeleton lang/calc.grm templates/C_-_Defines.pgt -o calc.h
java -jar target/jgoldie-1.0.jar skeleton --info templates/C-Sharp_-_Calitha.pgt      # what a template is and does
```

The eleven templates that ship with the Builder, plus a twelfth of our own (`Java_-_Static_Language.pgt`, described below),
are in `templates/`. The format is described in `docs/Template-desc.md` (the newer description, which adds the
`##PARAMETERS`, character-set, DFA and LALR blocks) and `docs/Template-desc-older.md` (which has the worked identifier-naming examples); the implementation follows both.

How it works: the template is parsed into an immutable tree of text lines, settings and blocks (`##SYMBOLS ... ##END-SYMBOLS`, nested
as the format requires, with line-numbered errors). Expansion walks the tree; each block type has a binding (`BlockBindings`) that turns the grammar's
table into one variable scope per repetition, and `%Variable%` references are resolved through the enclosing scopes. Identifiers (`%ID%`) and descriptions
come from `IdentifierGenerator` and `SymbolDescriptions`.

What the real templates required (none of it is obvious from the format description):

- **Encoding.** Some templates are ISO-8859-1 with non-breaking spaces. Files are decoded as UTF-8 when valid (BOMs honoured) and as Windows-1252 otherwise.
- **Tolerant tag lines.** Trailing whitespace after a tag is ignored; tags are case-insensitive; a template may end without a final newline (kept).
  A line is a tag only if it names a tag this format defines, so a C macro such as `a##b` is plain text; other lines starting with `##` produce a warning.
- **Settings.** `##DELIMITER`, `##RANGE-CHARS` and the `##ID-*` tags may appear at the top of the template (they then apply from that point on) or inside a
  block (they apply to that block, including nested blocks, and produce no output). Calitha and Delphi templates rely on the latter.
- **Repeated and unwrapped blocks.** The same block can appear any number of times, and `##SYMBOLS`, `##RULES`, `##CHAR-SETS`, `##DFA-STATES` and
  `##LALR-STATES` may be used with or without their `-TABLE` wrapper. `%Count%` and `%InitialState%` work either way.
- **The `%` character.** Templates are full of printf formats and modulus operators. A `%...%` that is not a variable in scope is left as written, and a
  failed match never swallows the `%` that starts a real variable (`%d%Index%` gives `%d0`).
- **Identifiers.** Rule and symbol identifiers that share a prefix are made unique together (`C - Defines` uses the prefix `PS` for both).

Behaviour that the format description does not specify, which I chose by judgment (please check these against the Builder if exact output matters):

1. **Names for punctuation in identifiers.** These match `BuilderUtility.CharNameShort` exactly, confirmed against GOLD Parser Builder's own decompiled source
   (`ProgramTemplate.cs` / `BuilderUtility.cs`): `-` is `Minus`, `+` is `Plus`, `(`/`)` are `LParen`/`RParen` (not `Lparan`/`Rparan`, an earlier guess this project
   has since corrected), `'` is `Apost`, `[`/`]` are `LBracket`/`RBracket`, `{`/`}` are `LBrace`/`RBrace`, `` ` `` is `Accent`, and so on for the rest of ASCII
   punctuation (`Times`, `Div`, `Semi`, `Eq`, `Lt`, `Gt`...). Any character the Builder doesn't name (everything outside ASCII punctuation) passes through
   literally, rather than becoming a synthetic `Uxxxx` name as an earlier version of this project guessed. A run of punctuation is one word (`--` is `Minusminus` in ProperCase);
   characters without a name become `U` plus their hex code.
2. **Defaults** when a template omits the tags: ProperCase, separator `_`, prefixes `Symbol` and `Rule`. These are the values in the format description's examples,
   and several shipped templates (Kessels, Generic - All Tables) omit `##ID-CASE` yet the documentation's output shows `Symbol_Minus`.
3. **`%Value.Padded%`** is right-aligned and **`%ID.Padded%`** is left-aligned, to the longest entry of the table.
4. **`%Delimiter%`** on the last item is as many spaces as the delimiter is wide (the newer description); the older one says "empty". An unset delimiter is empty.
5. **`%Name%`** of a non-terminal has no angle brackets (as stored in the CGT); `%Description%` does. Symbols that are not ordinary terminals
   (EOF, Error, Whitespace, comments) are described as `(Name)`, and terminals as `'+'` unless the grammar language lets them be written bare.
6. **`%Action.Name%`** is `Shift`, `Reduce Rule`, `Goto` or `Accept`, as in the format description's table.
7. **`%Chars.List%`** joins with the delimiter followed by a space (`48, 49, 50`, as in the description's example); `%Chars.RangeList%` collapses every run of two or more consecutive characters.
8. **XML encoding** escapes `& < > " '` and writes anything outside printable ASCII as `&#N;`.
9. Variable names are case-insensitive. Parameter variables (`%Name%`, `%Version%`...) exist only inside `##PARAMETERS`, as described.

## Pebble templates

[Pebble](https://pebbletemplates.io) is a general-purpose template engine. Compared with `.pgt` it has conditionals, macros, includes,
filters and expressions, so it can describe code generators that the `.pgt` format cannot. Goldie renders Pebble templates with the tables
of any `Language`:

```java
PebbleTemplateSource template = PebbleTemplateSource.load(Path.of("constants.peb"));
String code = new PebbleTemplateEngine().generate(template, language);
```

```
java -jar target/jgoldie-1.0.jar skeleton lang/calc.grm constants.peb -o Calc.java      # --info, --list, --eol, --charset, --id-case ...
java -jar target/jgoldie-1.0.jar pgt2pebble templates/C-Sharp_-_Calitha.pgt -o Calitha.peb
```

A template is ordinary Pebble. HTML auto-escaping is off (the output is code), and unknown variables are an error unless you pass `--lenient`
(or `withStrictVariables(false)`). Pebble's default of removing the first newline after a tag applies, so
`{% for r in rules %}`, a body line and `{% endfor %}` each on their own line produce just the body lines.

```
{% for symbol in symbols %}
public static final int {{ symbol.name | KebabUpperCase }} = {{ symbol.index }};
{% endfor %}
```

**Variables.** Everything is a plain map, list, string, integer or boolean (`PebbleModel` documents it in full):

| Variable | Contents |
|---|---|
| `grammar` | `name`, `version`, `author`, `about` (and `...Xml`), `caseSensitive`, `startSymbol`, `startSymbolName`, `filename` |
| `output` | `file`, `fileBase`, `filePath`, `path` (empty unless an output file is given) |
| `symbols[]` | `index`, `indexPadded`, `kind`, `kindName`, `name`, `nameXml`, `description`, `descriptionXml`, `id`, `idPadded`, `words` |
| `rules[]` | `index`, `indexPadded`, `nonterminalIndex`, `nonterminal`, `symbolCount`, `symbolIndices`, `description`, `descriptionXml`, `id`, `idPadded`, `words` |
| `charSets[]` | `index`, `count`, `chars` (code points), `ranges[]` (`start`, `end`), `xml` |
| `dfa` | `initialState`, `states[]` (`index`, `acceptIndex`, `edgeCount`, `edges[]` with `charSetIndex`, `target`) |
| `lalr` | `initialState`, `states[]` (`index`, `actionCount`, `actions[]` with `action`, `actionName`, `symbolIndex`, `value`) |

`id` uses the identifier settings of the generator (`--id-case`, `--id-separator`, `--symbol-prefix`, `--rule-prefix`; defaults as for `.pgt`).

**Filters.** Names are case-sensitive. The first three change letters only; the others split the text into words (runs of letters and digits, also
split where capitalisation changes) and join them. Text made only of punctuation, like the terminal `+`, becomes the names of the characters.

| Filter | `Add Exp` | `XMLParser` | `--` |
|---|---|---|---|
| `ProperCase` | `Add Exp` | `Xmlparser` | `--` |
| `Uppercase` | `ADD EXP` | `XMLPARSER` | `--` |
| `Lowercase` | `add exp` | `xmlparser` | `--` |
| `PascalCase` | `AddExp` | `XmlParser` | `Minusminus` |
| `CamelCase` | `addExp` | `xmlParser` | `minusminus` |
| `KebabCase` | `add-exp` | `xml-parser` | `minusminus` |
| `KebabUpperCase` | `ADD-EXP` | `XML-PARSER` | `MINUSMINUS` |

A list is treated as its words, so `{{ rule.words | PascalCase }}` works. **Functions:** `identifiers(idCase, separator, symbolPrefix, rulePrefix)`
(the identifiers a `.pgt` template would generate, with unique names and padding) and `rangeList(charSetIndex, rangeChars, delimiter)`.

**Descriptive fields.** A Pebble template can carry the same descriptive fields as a `.pgt` template as comment lines at the very start of the file,
for example `{# @template-name: ... #}`, `{# @language: ... #}`, `{# @system-version: ... #}`, `{# @file-extension: java #}` (also `engine-name`, `author`,
`notes`). They are removed before the template is compiled; `skeleton --info` shows them and the file extension names the default output file.

**Converting a `.pgt` template.** `pgt2pebble` produces a Pebble template that renders to the same text as the original: blocks become `for` loops,
every `%Variable%` becomes the expression it means in its block, `%Delimiter%` becomes `loop.last ? ... : ...`, and the `##ID-*` settings (also those set inside a
block) become `identifiers(...)` calls. Literal `{{`, `{%` and `{#` in the code being generated are escaped, and tags are written so that Pebble's newline trimming
cannot change the output. A setting that cannot be written as a Pebble string (a delimiter containing a backslash, or both kinds of quote) is reported
if, and only if, the template uses it.

**`##SYSTEM-VERSION`.** `.pgt` templates may declare `##SYSTEM-VERSION 'text'`, the name of the GOLD Parser engine the template is designed for.
Like the other descriptive tags it is informative for now (it may later be used to categorize templates): it is available as
`TemplateHeader.systemVersion()`, shown by `skeleton --info`, and carried through conversion. (The format description attributes that sentence to `##ENGINE-NAME`;
both tags exist side by side here.)

**Packaging.** Pebble 4.1.3 (`io.pebbletemplates:pebble`) is a dependency; `mvn package` copies it and its dependencies to `target/lib`, which the jar's manifest names,
so `java -jar target/jgoldie-1.0.jar` keeps working from that folder. SLF4J may print a "no providers" notice; add a binding such as `slf4j-simple` to silence it.

**What has and has not been checked.** The case styles, the data model, directive parsing, `##SYSTEM-VERSION`, the converter's output text and the
`pgt2pebble` command are covered by tests that run without Pebble. The converter was also checked by evaluating its output with a small interpreter for the
Pebble subset it emits (not part of this project): for all eleven shipped templates with four grammars, with newline trimming on and off, and for 18 adversarial
templates (braces next to variables, delimiters, blank lines after tags...), the result equals the `.pgt` generator's output exactly. **The code that calls the real Pebble engine
(`PebbleTemplateEngine`, `GoldieExtension`, `CaseFilter`) has now been run against Pebble 4.1.3** (built from its source tag, with unbescape 1.1.7 and slf4j-api 2.0.20; Caffeine
and the servlet loaders were left out). Running it found one converter bug, now fixed: Pebble drops a line break after a closing `}}` as well as after `%}`, so the converter
writes each line break that would follow one as the expression `{{ "<LF>" }}` (a real line feed between the quotes; Pebble does not process `\n` in strings). The
tests that exercise it (`PebbleEngineTest`, `PebbleEquivalenceTest`, `PebbleCommandTest`); the most important is `PebbleEquivalenceTest`, which renders every converted template with
the real engine and compares it with the `.pgt` output. If one fails after a Pebble upgrade, the likely causes are the signature of a Pebble interface (`Filter.apply`,
`Function.execute`) or Pebble's newline trimming.

## Diagnostics: error recovery, positions and rich messages

**Several errors per file.** `GoldEngine.check(source, filename)` never throws on bad input. It returns a `ParseReport` with
every problem found, sorted by position, and the parse tree if there were none. (`parse` still throws at the first error, as before.)
After a syntax error `LalrParser.parseRecovering` repairs the parse in this order of preference: delete the offending token when
the one after it fits; assume the one terminal that would make it fit was missing (inserted); otherwise panic, dropping input tokens
and, if needed, parser states until some token fits again. An error within two tokens of a repair is not reported, because it is
usually an effect of the repair; at most 100 errors are collected; a parse that cannot make the end of input fit stops there. Text the
lexer could not tokenize is reported too, and a parse error right behind it is left out as a likely consequence. A tree is only returned for
input without errors, since after a repair it would not match the text. A custom `Parser` that does not override
`parseRecovering` reports only its first error.

**Positions.** `SourceSpan` (and so every token) has `endLine`, `endColumn` (just after the last character, so exclusive) and `offset()`
/ `endOffset()` (absolute, 0-based UTF-16). `Token.endLine()`, `endColumn()`, `offset()` and `endOffset()` are the shortcuts. The
five-argument `SourceSpan` constructor still exists for single-line text. The saved `.pt`/`.tk` files are unchanged, to stay compatible with
the original tool's format.

**Diagnostics.** A `Diagnostic` is data: severity, kind (`invalid-token`, `unexpected-token`, `unexpected-eof`, `unterminated`), message,
span, the text found, the full list of expected terminals (as in `UnexpectedTokenException`, e.g. `'('`, `'-'`, `Number`), and an optional
`Suggestion` (insert or delete). Three `DiagnosticRenderer`s show it:

- `TextDiagnosticRenderer`: `f.calc(1:6): Unexpected /: '/'. Expected: '(', '-', Number`, with the list shortened after 10 names (0 means all).
- `JsonDiagnosticRenderer`: one JSON document with 1-based `line`/`column`/`endLine`/`endColumn`, absolute `offset`/`endOffset`, an LSP-style
  0-based `range`, `found`, the whole `expected` list and the `suggestion`, so an editor or language server can use it directly.
- `RichDiagnosticRenderer`: the source line with underlines, as the Rust compiler does it:

```
error: expected `)` or `;`, found `print`
 --> src/main.lets:1:21
  |
1 | let f = Foo { x: y }
  |                     ^ help: add `;` here
2 |
3 | print(f);
  | ----- unexpected token
```

When one terminal would repair the error, the main mark is where it belongs (the end of the previous token) and the unexpected token is
a secondary mark; a token to delete is shown as `= help: remove `x``. Tabs show as four spaces, no colours are used, and lines far apart
are separated by `...`. Whether a missing terminal is suggested *with its text* is a convention: punctuation and all-lower-case words are
taken to be fixed text (`;`, `end`), names such as `Number` are not (the error is still repaired, but with no suggestion).

On the command line, `jgoldie parse` reports every error (one line each on stderr, then `N Error(s)`), and has `--rich-diagnostics`,
`--json-diagnostics` (the JSON goes to stdout and nothing else does), `--max-expected <n>` and `--max-errors <n>`.

### grmc

By default `grmc` prints only the number of problems, the hint about `--report` when there are conflicts, and
the name of the saved file:

    0 Error(s), 5 Warning(s)
    Run again with --report for an explanation of the conflicts.
    Saving CGT to 'test-conflicts.cgt'

To see the problems, ask for them: every syntax error in the `.grm` is listed (not only the first), with the tokens
that would have been accepted, followed by the later checks (undefined or unused symbols, conflicts). Messages that
span the whole grammar, such as conflicts, are shown without an excerpt. Errors go to stderr and warnings to stdout.

    grmc my.grm --rich-diagnostics   # source line and underlines, like a compiler
    grmc my.grm --text-diagnostics   # file(line:col): message, one per line
    grmc my.grm --json-diagnostics   # one JSON document on stdout, nothing else
    grmc my.grm --max-expected 0     # name every expected token
    grmc my.grm -s                   # silent: print nothing, the exit code tells

## Error messages, LALR reports, and more code generation

**"Expected" lists in syntax errors.** `UnexpectedTokenException` now also carries `expected()`: descriptions of every
terminal (and "end of input") the parser's LALR table would have accepted at that point, in the order they are written,
e.g. `Unexpected /: '/'. Expected: '(', '-', Number`. The message lists at most 10 and then summarises the rest
(`, ... (6 more)`); `expected()` itself is never shortened. Building the list costs nothing unless the parser actually
fails, since it only reads the state's own action table.

**`grmc --report`.** Writes `<output>.report.txt`: every LALR state with its kernel and closure items (`bison -v`
style), its shift/reduce/goto/accept actions, and for every conflict found during generation a plain-language
explanation plus a *shortest input* that reaches it, e.g. `if Id Id . else` for the classic dangling-else conflict.
"Shortest" means fewest input tokens, found by Dijkstra's algorithm over the parser's states (`ShortestInputs`), where
a non-terminal costs as many tokens as the shortest string it can derive — not the fewest grammar symbols, which can
be a different (and longer) answer. A `.` marks the parser's position; literal terminals are quoted so a literal `.`
cannot be mistaken for it. `LalrGenerator` can keep its item sets and conflicts as data (`LalrAnalysis`) instead of
only turning them into diagnostic text; `ReduceReduceChecker.find` likewise returns conflicts as data. Compiling
without `--report` and hitting conflicts now also prints `Run again with --report for an explanation of the conflicts.`
The report always uses `\n` regardless of platform, so its text is identical on every operating system (checked by
running the test suite with the line separator forced to `\r\n` as well as the normal `\n`).
Verified against the real parse tables, not just by reading the report's text: for several grammars with real
conflicts (dangling-else, ambiguous expression grammars, a grammar where the cheapest route needs more grammar symbols
but fewer tokens, and the bundled `test-conflicts.grm`), each shortest input is replayed through the actual LALR tables
and must both reach the reported state and have no valid shorter alternative (checked by exhaustive search up to that
length).

**Java templates and seven-to-nine case filters.** `CaseStyle` (used by both `.pgt`'s `%ID%` and Pebble's filters) grew
`SnakeCase` and `SnakeUpperCase` alongside the requested `ProperCase`, `Uppercase`, `Lowercase`, `PascalCase`,
`CamelCase`, `KebabCase` and `KebabUpperCase`. `JavaEscape` (new) escapes text for a Java string literal or comment —
doubled backslashes (which also defuses `\u0041`-style sequences so they survive even inside a comment), short
escapes for quotes and control characters, octal for the rest, and `\uXXXX` for anything outside printable ASCII.
It is exposed as the `EscapeJava` Pebble filter and as `.Java` variables in `.pgt` templates (`%Name.Java%`,
`%Description.Java%`, etc., alongside the existing `.XML` ones), with the matching conversions in `pgt2pebble`.
Checked against the real `javac`, not just by reading escaped output: 400+ random strings (nested quotes, raw
backslashes, surrogate pairs, control characters, text that looks like a comment terminator) are escaped, embedded as
Java string literals *and* as comments in a generated source file, compiled with the JDK compiler, and read back —
every one must equal the original exactly.

**A Java "static language" template**, `templates/Java_-_Static_Language.pgt`, the Java counterpart of the original
Goldie's `staticlang`: it embeds a compiled grammar in one Java class, built with `Language.Builder`, so a program
needs no `.cgt` file at startup (`Calc.language()`, `Calc.engine()`, `Calc.parse(text)`, `Calc.SYMBOL_xxx`/`Calc.RULE_xxx`
constants). Every DFA and LALR state becomes its own method, because the JVM limits a method to 64 KB; this was
checked against `dlex.cgt` (724 DFA states, 202 LALR states, the resulting source is over a megabyte), which compiles
and runs correctly. Checked against the real `javac` for both `calc` and `dlex`: the generated source is compiled, the
class is loaded and exercised through reflection, and it parses correctly and raises the new "Expected" list on bad
input.

## Checked against the real GOLD Parser Builder source

A decompiled copy of GOLD Parser Builder's own implementation (`ProgramTemplate.cs`, `BuilderUtility.cs`, `TemplateTag.cs`,
`TemplateText.cs`, `TemplateHeader.cs` and related files) became available and was read in full. Where it disagreed with this
project's earlier, unsourced guesses, five files were corrected to match it:

- **`SpecialCharacterNames.java`**: the special-character-to-word table had several wrong spellings, now fixed to match
  `BuilderUtility.CharNameShort` exactly — `Apost` (was `Apos`), `LParen`/`RParen` (was `Lparan`/`Rparan`), `LBracket`/`RBracket`
  (was `Lbracket`/`Rbracket`), `LBrace`/`RBrace` (was `Lbrace`/`Rbrace`), `Accent` (was `Accentgrave`). This changes generated
  identifiers for any grammar with parentheses, brackets or braces as literals — for example `calc.grm`'s
  `RULE_VALUE_LPARAN_RPARAN` is now `RULE_VALUE_LPAREN_RPAREN` — so every place that name appeared (tests, this README) was
  updated to match. A character outside the Builder's own table (anything non-ASCII) is now passed through literally, as
  `CharNameShort`'s own default case does, rather than becoming an invented `Uxxxx` name.
- **`IdCase.java`** (a direct, minimal dependency of `RenderSettings.java` and `TemplateParser.java`, both listed): `GetTypeCase`
  never errors on a bad `##ID-CASE` value, it silently falls back to `AsIs`; `parse` now matches that instead of throwing, and
  also accepts `PascalCase` as the confirmed synonym for `Propercase` that `GetTypeCase` itself recognises. `Camelcase` is
  real camelCase now (`IdCase.CAMEL`): the first word of the identifier, the prefix if there is one, is lower case and the
  rest are capitalised; `IdCase.apply(word, firstWord)` carries the position.
- **`SettingType.java`** / **`RenderSettings.java`**: `IsGlobalName` recognises four settings this project didn't — `ID-USE-RULE-BODY`,
  `TRUE-VALUE`, `FALSE-VALUE`, `UNSET-VALUE` — so a template using them used to be rejected as having an unknown tag. They're
  recognised and stored faithfully now, with the Builder's own default (`ID-USE-RULE-BODY` is true unless the value is
  case-insensitively exactly `"False"`). `ID-USE-RULE-BODY False` now makes rule identifiers use only the rule's head
  (`IdentifierSettings.useRuleBody`; also `--no-rule-body` and a 5th argument of the Pebble `identifiers()` function).
  The reference never substitutes `TRUE-VALUE`/`FALSE-VALUE`/`UNSET-VALUE` (they serve GOLD 5's group table), so this
  project's use of them is its own: `##TRUE-VALUE`/`##FALSE-VALUE` replace `True`/`False` in `%CaseSensitive%`, and
  `##UNSET-VALUE` replaces a blank or `(Unknown)` Name/Version/Author/About in `##PARAMETERS`.
- **`TemplateParser.java`**: two confirmed fixes. `CleanValue` trims the text between a value's quotes, not just removes the
  quotes, so `##DELIMITER ' '` is an *empty* delimiter, not a one-space one — matched exactly, including the part that looks
  like a quirk. And `PROPERTIES`/`PRODUCTIONS`/`PRODUCTION-TABLE`/`PRODUCTION-SYMBOLS` are accepted as the Builder's own
  synonyms for `PARAMETERS`/`RULES`/`RULE-TABLE`/`RULE-SYMBOLS`, normalised before any other lookup, without needing to change
  `BlockType.java`'s own tag names.
- **`TemplateHeader.java`**: checked field-by-field against the reference's own header class and found to already match exactly
  (same seven fields, same names); no change was needed, beyond a doc comment recording that the check was done.

One thing deliberately **not** changed to match the reference: GOLD's own tag line must start with `##` at the very first column,
no leading whitespace at all, while this project tolerates an indented tag (and has a test for it). No bundled template needs
the leniency, but being more forgiving than GOLD here never produces different output for a real template, so it was kept.
`%Variable%` expansion (`VariableExpander.java`) works differently in the reference: an unterminated or unrecognised
`%...%` is consumed and replaced (usually with nothing). That one difference is kept on purpose, because it keeps printf-style
format strings intact. The other two are now matched: `%%` is a literal `%` (so `100%%` becomes `100%`), and `%COL:n%` pads
with spaces up to column `n` of the current line. `pgt2pebble` handles `%%` the same way but leaves `%COL:n%` as literal text.

## What is not ported

- **`altercgt`**, **`gendocs`**, **`updateServerDocs`**: auxiliary tools (`gendocs` / `updateServerDocs` are for the author's website).
- The tutorial text under `tutorial/` is not included.

## Verification

- JUnit 5 tests
  (`mvn test`). Highlights: `CgtDumperTest` reproduces the original D `dumpcgt` output for `calc.cgt`
  **byte for byte** (`src/test/resources/original-dumpcgt/calc.cgt.txt`); all five bundled `.cgt` files load, validate and survive a write/read round trip;
  every bundled `.grm` file parses with `grm.cgt`; lexer backtracking, error merging, comment modes, line endings and invalid UTF
  are covered; the compiler tests cover keyword-vs-identifier priority, case and ANSI mapping, set arithmetic, regex features,
  conflicts, every diagnostic, 20,000-character literals and `{All Valid}`-sized sets, plus the GOLD-equivalence checks above.
  The DFA minimizer is tested for identical behaviour (an equivalence walk of both tables and a fuzz test that compares tokens, positions and error tokens of
  thousands of random inputs), for minimality (an independent table-filling implementation must find exactly as many groups of indistinguishable states as the
  minimizer leaves), and by checking that deliberately broken minimizers make those tests fail.
  The template tests include a round trip that writes out every table of `calc`, `grm`, `tmpl` and `dlex` through every block type, reads the text back
  into a `Language`, and requires it to equal the original; all eleven shipped templates are expanded for four grammars and checked for unexpanded
  variables; and the Kessels C arrays are checked for declared size against actual entries.


## inspect-cgt

`jgoldie inspect-cgt file.cgt` shows every record of a GOLD CGT v1.0 file as a tree (names resolved, `--no-resolve`
for bare indices, `--raw` for the raw field values, `--group` to group by record type, `--ascii` for plain characters).
Section options (`-p -s -t -n -r -d -l -f -c -a`, `--summary`) choose what is shown, `--state N` narrows `--dfa`/`--lalr`
to one state, `--check` runs an integrity check (counts, indices, dangling references, EOF/Error symbols).
The file may be damaged: whatever could be read is shown and the exit code is 1. `--diff other.cgt` shows only
the differences (`[+]`, `[-]`, `[~]`), matching records by name, or by index with `--diff-index`; for example
`inspect-cgt gold.cgt --diff mine.cgt` shows how a grammar compiled with `grmc --gold` differs from the same one
compiled by GOLD Parser Builder. `-n` means `--nonterminals` here (not `--no-filename`, which has no short form).
Without `-o` the tree is printed; with `-o file` it is written as UTF-8.

## cgt2grm

`jgoldie cgt2grm file.cgt` rebuilds a grammar from a compiled table (`-o file.grm`, `-o -` for the screen,
`--no-comments`). A CGT keeps the rules and the lexer's automaton, not the grammar's text, so the terminals' patterns are
derived from the automaton (the DFA is minimised, then converted to a regular expression by state elimination;
keywords that the DFA hands to their own terminals are folded back out of patterns such as an identifier), character
sets get new names (built from `{Letter}`, `{Printable}`... plus or minus a few characters), and comments and layout are gone.
Sets are named after what they hold (`{Hex Digit}`, `{Letter Plus Underscore}`, `{Printable Minus Quote}`; well-known
ones such as `{Hex Digit}` are defined once and reused), alternatives with a common beginning or end are merged
(`'<' | '<=' | '<<'` becomes `'<' ('=' | '<')?`...), and a long alternation continues on lines that start with `|`, as does
a long set definition with `+` / `-` (the grammar language allows a line break only there, so a pattern inside parentheses
stays on one line). GOLD cannot name a sub-pattern, only a set, so repeated sub-patterns are shared by factoring, not by name.
Compiling the result gives a language that scans and parses the same way; `GrammarDecompilerTest` checks this for every
bundled `.cgt` by comparing the lexers on a product automaton. An existing output file is not overwritten unless
`--force` is given, so the original grammar next to the table is safe.

## Virtual terminals

`"Virtual Terminals" = IndentInc IndentDec` (or quoted, `'==>' '<=='`; separated by spaces, no commas) puts terminals in the
symbol table that the lexer never produces, for languages like Python where the program has to create tokens such as an
increase or decrease of indentation. Rules use them like any terminal. At run time lex, insert the tokens, then parse:

```java
LexResult lexed = engine.lex(source);
Symbol inc = language.symbolsNamed("IndentInc").get(0);          // language.virtualTerminals() lists them all
List<Token> tokens = new ArrayList<>(lexed.tokens());
tokens.add(index, TerminalToken.virtual(inc, tokens.get(index).span()));   // empty text, placed where you say
ParseResult parsed = engine.parse(lexed.withTokens(tokens));
```

`grmc` rejects a name that is also given a pattern; in the compiled table a virtual terminal is an ordinary terminal that no DFA
state accepts, and `cgt2grm` rebuilds the `"Virtual Terminals"` parameter from exactly those.

## lint

`jgoldie lint grammar.grm` (or a compiled `.cgt`) warns about likely mistakes: terminals no rule uses (`unused-terminal`),
non-terminals that cannot be reached from the start symbol (`unreachable`) or that derive no sentence (`non-productive`;
an error when it is the start symbol), left recursion, direct, indirect or hidden behind something that can be empty
(`left-recursion`; direct left recursion is normal for LALR, so `--skip left-recursion` silences it), and rules the parser
table never reduces (`never-reduced`, usually hidden by a conflict), and each LALR conflict with the shortest input that
causes it (`conflict`, see [Conflict examples](#conflict-examples); only for a `.grm`, since a `.cgt` has no item sets). Findings show the grammar's line like compiler
messages (`--text-diagnostics`, `--json-diagnostics` as for `parse` and `grmc`); `--skip a,b` turns checks off.
Exit code 0 = nothing found, 1 = findings, 2 = error. The analysis is `GrammarLinter` and works on the tables.

## Graphviz output (`grmc --dot`, `--dot-tree`)

`jgoldie grmc g.grm --dot` writes `g.cgt.nfa.dot` and `g.cgt.dfa.dot` (the lexer; the DFA's start state has an arrow from nowhere and accepting
states are named after their terminal) and `g.cgt.lalr.dot`, the LALR state graph: circles for states, solid edges for shifts, dashed edges for gotos,
and red boxes for the rules that get reduced, reached by edges labelled with the lookahead terminals (long lists are cut after 8). `--dot-tree sample`
parses a sample with the compiled grammar and writes `g.cgt.tree.dot`, its parse tree (ellipses for rules, grey boxes for tokens with their text); the
grammar is saved even if the sample fails to parse (exit code 1). Render with `dot -Tsvg g.cgt.lalr.dot -o lalr.svg`. The generators are `DotWriter.lalr` and `DotWriter.parseTree`.

## lex

`jgoldie lex lang/calc.grm [source-file]` lists the tokens the lexer finds, without parsing, to debug terminal patterns: one line per token
with its position (`line:col-line:col`, end exclusive), its offsets (`[start,end)`), the accepting terminal and the text. Whitespace,
comments and unrecognised text show their kind (`Whitespace (Whitespace)`, `Error (Error)`). The language can be a `.grm` (compiled on the fly)
or a `.cgt`; the source comes from a file, `--text "1 + 2"` (`\n`, `\t` are unescaped) or standard input. `-s` hides whitespace and comments,
`--errors-only` shows just what could not be tokenized, `--no-eof` drops the EOF token. Exit code 1 if there were lexical errors.

## Samples

`lang/samples/` has small grammars with example inputs (expressions, JSON, an INI-like config, character codes, case-insensitive keywords,
a grammar with a conflict and one with errors) and a walk-through of `parse`, `grmc`, `lex`, `lint` and `--report`: see
[lang/samples/README.md](lang/samples/README.md).

## fmt

`jgoldie fmt lang/calc.grm` prints a formatted grammar (`--write` rewrites files, `--check` is for CI). It only changes white space: it lines up
`=` and `::=`, puts continuation bars under them and keeps comments. See [docs/formatter.md](docs/formatter.md).

## Language server

`java -jar target/jgoldie-1.0-lsp.jar` (or `jgoldie lsp`; `--host`, `--port` for TCP, `--verbose` for a banner and message trace) starts a language server for `.grm` files (squiggles for compile errors and lint warnings (a conflict is one warning on its rule, with the shortest input in the message), quick fixes, go to definition,
references, rename, hover with FIRST/FOLLOW sets, outline and workspace symbols, completion and syntax highlighting with configurable colours for `<nonterminals>`, `{sets}` and terminals). `mvn package` builds it as a second, self-contained jar.
Editor setup and design decisions: [docs/lsp-server.md](docs/lsp-server.md). A VS Code extension that applies your colours file is in `editors/vscode`.

## Conflict examples

`grmc` explains each LALR conflict with an input and the two competing readings, not only the state number
(`--report` adds the same to its conflict list). The `•` is where the parser is and each `[...]` is one rule applied:

    warning: Shift-Reduce conflict, assuming shift:
      = note: In LALR State #5
              Either shift: else
              Or reduce a rule:
                <Stmt> ::= if Id <Stmt>
              Example input that triggers it:
                if Id if Id Id • else
              Shift (the parser does this):
                if Id [<Stmt> if Id Id • else Id]
              Reduce (ignored):
                [<Stmt> if Id [<Stmt> if Id Id] • else Id]

The input is searched for (cheapest in tokens) so that each reduction can really be followed by the lookahead. When LALR has
merged states reached in different contexts, no single input fits every reduction and each one is shown with its own.

`jgoldie lint` and the language server show the short form of the same explanation, as one finding per conflict on the
rule involved (`--skip conflict` turns it off; the server then keeps the compiler's own conflict warning):

    warning: shift/reduce conflict in state 4 on +:
      after:   Number + Number
      shift:   <E> ::= <E> . + <E>      (keep reading +)
      reduce:  <E> ::= <E> + <E> .      (finish <E> first)
      The parser shifts; the reduce is dropped.

Here `1 + 2 + 3` is ambiguous: it groups as `(1+2)+3` (reduce) or `1+(2+3)` (shift).

### grmc-all

Compiles every `.grm` file in a folder (and its subfolders), saves each grammar that compiles as a `.cgt` file (next to the grammar, or under `--cgt-dir` keeping the subfolders) and writes a plain-text report: a summary, one line per
grammar (`OK`, `FAILED` or `CRASHED`, with error and warning counts and the time taken) and the problems of each
grammar that did not compile. A failing grammar does not stop the others; the exit code is 1 if any failed.

```
java -jar target/jgoldie-1.0.jar grmc-all                                  # test-grammars -> grmc-report.txt
java -jar target/jgoldie-1.0.jar grmc-all -d my-grammars -o results.txt --gold
```

Options: `-d, --dir <folder>` (default `test-grammars`), `-o, --out <filename>` (default `grmc-report.txt`), `-c, --cgt-dir <folder>`, `-v, --verbose`, `--gold`, `--minimize`.
The reusable parts are `GrammarBatch` (compile a list of files, one `GrammarOutcome` each) and `GrammarBatchReport`
(render outcomes as text) in `goldie.grmc`.
