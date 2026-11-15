# Goldie for Java

A Java 21 port of [Goldie](http://www.semitwist.com/goldie), the GOLD Parser engine originally written in D.
It loads grammars compiled by GOLD Parser Builder (`.cgt` files), tokenizes source text with the grammar's DFA,
parses it with its LALR tables, and gives you a parse tree.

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
| `goldie.tools` | CLI: `GoldieCli`, `ParseCommand`, `DumpCgtCommand`, `CgtDumper`, tree formatters |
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

## What is not ported

- **`grmc`**, the grammar compiler (`.grm` to `.cgt`: DFA/NFA construction and LALR generation, about 3,400 lines of D).
  Use GOLD Parser Builder (or the original D `grmc`) to produce `.cgt` files; those are fully supported.
- **`altercgt`**, **`gendocs`**, **`updateServerDocs`**: auxiliary tools (`gendocs` / `updateServerDocs` are for the author's website).
- **`staticlang` and the generated "static" language modules** (`goldie.langs.*`, `calculatorStatic`): these generate D code that uses D
  compile-time features and have no Java equivalent. The dynamic engine covers the same use cases.
- The tutorial text under `tutorial/` is not included.

## Verification

- 107 JUnit 5 tests (`mvn test`). Highlights: `CgtDumperTest` reproduces the original D `dumpcgt` output for `calc.cgt`
  **byte for byte** (`lang/calc.cgt.txt`); all five bundled `.cgt` files load, validate and survive a write/read round trip;
  every bundled `.grm` file parses with `grm.cgt`; lexer backtracking, error merging, comment modes, line endings and invalid UTF are covered.
- In the environment this was built in there was no Maven or network, so I compiled with `javac` and ran the tests with a small
  stand-in for the JUnit API. The `pom.xml` is standard but **has not been run through Maven**.
