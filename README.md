# Goldie for Java

A Java 21 port of [Goldie](http://www.semitwist.com/goldie), the GOLD Parser engine originally written in D.
It loads grammars compiled by GOLD Parser Builder (`.cgt` files), tokenizes source text with the grammar's DFA,
parses it with its LALR tables, and gives you a parse tree. It also includes a **grammar compiler** that turns
`.grm` grammar definitions into those tables, so GOLD Parser Builder is not required.

```java
GoldEngine engine = GoldEngine.fromCgt(Path.of("lang/calc.cgt"));
ParseResult result = engine.parse("(1 + 2) * 3");
Token root = result.root();                 // <Add Exp>
System.out.println(root);                   // (1+2)*3
```

## Build, test, run

```
mvn verify                                   # compiles, runs the tests, builds target/goldie-0.9.0-SNAPSHOT.jar
java -jar target/goldie-*.jar --help
java -jar target/goldie-*.jar parse lang/valid_sample2.calc -p
java -jar target/goldie-*.jar dumpcgt lang/calc.cgt
echo "(1+2)*3" | java -jar target/goldie-*.jar calc
java -jar target/goldie-*.jar generic-parse lang/valid_sample2.calc lang/calc.cgt
```

Compile a grammar yourself and use it immediately:

```java
Language language = new GrammarCompiler().compileFile(Path.of("lang/calc.grm")).language();
GoldEngine engine = GoldEngine.of(language);
CgtWriter.save(language, Path.of("calc.cgt"));      // optional: write a .cgt for other GOLD engines
```

```
java -jar target/goldie-*.jar grmc lang/calc.grm -o calc.cgt -v      # --gold, --dot also available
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
| `goldie.tools` | CLI: `GoldieCli`, `ParseCommand`, `DumpCgtCommand`, `GrmcCommand`, `CgtDumper`, tree formatters |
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
| `tools/parse`, `tools/dumpcgt` | `ParseCommand`, `DumpCgtCommand` |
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

## What is not ported

- **`altercgt`**, **`gendocs`**, **`updateServerDocs`**: auxiliary tools (`gendocs` / `updateServerDocs` are for the author's website).
- **`staticlang` and the generated "static" language modules** (`goldie.langs.*`, `calculatorStatic`): these generate D code that uses D
  compile-time features and have no Java equivalent. The dynamic engine covers the same use cases.
- The tutorial text under `tutorial/` is not included.

## Verification

- 178 JUnit 5 tests (`mvn test`). Highlights: `CgtDumperTest` reproduces the original D `dumpcgt` output for `calc.cgt`
  **byte for byte** (`lang/calc.cgt.txt`); all five bundled `.cgt` files load, validate and survive a write/read round trip;
  every bundled `.grm` file parses with `grm.cgt`; lexer backtracking, error merging, comment modes, line endings and invalid UTF
  are covered; the compiler tests cover keyword-vs-identifier priority, case and ANSI mapping, set arithmetic, regex features,
  conflicts, every diagnostic, 20,000-character literals and `{All Valid}`-sized sets, plus the GOLD-equivalence checks above.
- In the environment this was built in there was no Maven or network, so I compiled with `javac` and ran the tests with a small
  stand-in for the JUnit API. The `pom.xml` is standard but **has not been run through Maven**.
