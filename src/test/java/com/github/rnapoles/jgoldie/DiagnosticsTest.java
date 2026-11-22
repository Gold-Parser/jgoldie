package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.diagnostic.Diagnostic;
import com.github.rnapoles.jgoldie.diagnostic.JsonDiagnosticRenderer;
import com.github.rnapoles.jgoldie.diagnostic.RichDiagnosticRenderer;
import com.github.rnapoles.jgoldie.diagnostic.TextDiagnosticRenderer;
import com.github.rnapoles.jgoldie.parser.LalrParser;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.lexer.LexResult;
import com.github.rnapoles.jgoldie.token.Token;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Error recovery, token positions, and the three ways of showing a {@link Diagnostic}. */
class DiagnosticsTest {
    private final GoldEngine calc = GoldEngine.fromCgt(TestLanguages.lang("calc.cgt"));

    /** A small language with statements, so a missing {@code ;} can be reported like a real compiler does. */
    private final GoldEngine lets = GoldEngine.of(new GrammarCompiler().compile(String.join("\n",
            "\"Name\" = 'Lets'",
            "\"Start Symbol\" = <Stms>",
            "{String Chars} = {Printable} - [\"]",
            "Id = {Letter}{Alphanumeric}*",
            "Num = {Digit}+",
            "<Stms> ::= <Stm> <Stms> | <Stm>",
            "<Stm> ::= let Id '=' <Val> ';' | print '(' <Val> ')' ';'",
            "<Val> ::= Id | Num | Id '{' Id ':' Id '}'",
            ""), "lets.grm").language());

    private static List<String> messages(ParseReport report) {
        return report.diagnostics().stream().map(Diagnostic::toString).collect(Collectors.toList());
    }

    // ---- positions --------------------------------------------------------------------------------

    @Test
    void tokensKnowWhereTheyEndAndTheirAbsoluteOffset() {
        LexResult lexed = calc.lex("12 +\n  345", "f");
        Token twelve = lexed.tokens().get(0);
        assertEquals(1, twelve.line());
        assertEquals(1, twelve.column());
        assertEquals(1, twelve.endLine());
        assertEquals(3, twelve.endColumn(), "the end is just after the last character");
        assertEquals(0, twelve.offset());
        assertEquals(2, twelve.endOffset());

        Token big = lexed.tokens().stream().filter(t -> t.toString().equals("345")).findFirst().orElseThrow();
        assertEquals(2, big.line());
        assertEquals(3, big.column());
        assertEquals(2, big.endLine());
        assertEquals(6, big.endColumn());
        assertEquals(7, big.offset());
        assertEquals(10, big.endOffset());
    }

    @Test
    void aTokenThatContainsLineBreaksEndsOnALaterLine() {
        // The whitespace between "+" and "3" is one token: a line break and two spaces (CRLF counts as one break).
        LexResult lexed = calc.lex("1 +\r\n  3", "f");
        Token gap = lexed.tokens().stream().filter(t -> t.type().name().equals("WHITESPACE")).skip(1).findFirst().orElseThrow();
        assertEquals(1, gap.line());
        assertEquals(4, gap.column());
        assertEquals(2, gap.endLine());
        assertEquals(3, gap.endColumn());
        assertEquals(3, gap.offset());
        assertEquals(7, gap.endOffset());
    }

    @Test
    void aNonTerminalSpansFromItsFirstToItsLastToken() {
        Token root = calc.parse("1 +\n 22", "f").root();
        assertEquals(1, root.line());
        assertEquals(1, root.column());
        assertEquals(2, root.endLine());
        assertEquals(4, root.endColumn());
        assertEquals(0, root.offset());
        assertEquals(7, root.endOffset());
    }

    // ---- recovery ---------------------------------------------------------------------------------

    @Test
    void aValidSourceHasATreeAndNoDiagnostics() {
        ParseReport report = calc.check("(1 + 2) * 3", "f");
        assertTrue(report.succeeded());
        assertTrue(report.diagnostics().isEmpty());
        assertNotNull(report.root());
    }

    @Test
    void severalErrorsAreReportedInOnePass() {
        ParseReport report = calc.check("1 + * 3 + 4 ) 5", "f.calc");
        assertFalse(report.succeeded());
        assertNull(report.tree());
        assertEquals(List.of(
                "f.calc(1:5): Unexpected *: '*'. Expected: '(', '-', Number",
                "f.calc(1:13): Unexpected ): ')'. Expected: '+', '-', end of input"), messages(report));
        assertThrows(IllegalStateException.class, report::root);
    }

    @Test
    void theFirstErrorIsTheSameAsTheOneTheParserThrows() {
        ParseReport report = calc.check("10 + / 20", "f");
        Diagnostic d = report.diagnostics().get(0);
        assertEquals("f(1:6): Unexpected /: '/'. Expected: '(', '-', Number", d.toString());
        assertEquals(List.of("'('", "'-'", "Number"), d.expected());
        assertEquals("/", d.found());
        assertEquals(Diagnostic.Kind.UNEXPECTED_TOKEN, d.kind());
        assertEquals(1, report.diagnostics().size());
    }

    @Test
    void aTokenThatIsInTheWayIsSuggestedForDeletion() {
        Diagnostic d = calc.check("10 + / 20", "f").diagnostics().get(0);
        assertEquals(Diagnostic.Suggestion.Action.DELETE, d.suggestion().action());
        assertEquals("remove `/`", d.suggestion().describe());
        assertEquals(5, d.suggestion().at().offset());
    }

    @Test
    void aMissingTokenIsSuggestedForInsertionAtTheEndOfTheInput() {
        ParseReport report = calc.check("(1 + 2", "f");
        Diagnostic d = report.diagnostics().get(0);
        assertEquals(Diagnostic.Kind.UNEXPECTED_EOF, d.kind());
        assertEquals("f(1:7): Unexpected end of input. Expected: ')', '+', '-'", d.toString());
        assertEquals("add `)` here", d.suggestion().describe());
        assertEquals(1, report.diagnostics().size());
    }

    @Test
    void anExpectationThatCannotBeRepairedHasNoSuggestionAndTheParseStops() {
        ParseReport report = calc.check("1 +", "f");
        assertEquals(1, report.diagnostics().size());
        assertNull(report.diagnostics().get(0).suggestion(), "'(', '-' and Number all fit, so none is suggested");
    }

    @Test
    void anErrorRightAfterARepairIsNotReportedAgain() {
        // Both the 2nd and 3rd token are wrong; the second problem is a consequence of how the first was handled.
        ParseReport report = lets.check("let x = = 1;\nlet y = 2;", "f");
        assertEquals(1, report.diagnostics().size(), messages(report).toString());
    }

    @Test
    void parsingResumesAtTheNextStatement() {
        ParseReport report = lets.check("let x = 1;\nlet y = ;\nprint(x)\nprint(y);\nlet = 3;\nlet z = 4;", "f");
        assertEquals(List.of(
                "f(2:9): Unexpected ;: ';'. Expected: Id, Num",
                "f(4:1): Unexpected print: 'print'. Expected: ';'",
                "f(5:5): Unexpected =: '='. Expected: Id"), messages(report));
    }

    @Test
    void theErrorLimitStopsTheParse() {
        var parser = new LalrParser();
        LexResult lexed = lets.lex("let = 1;\nlet = 2;\nlet = 3;\n", "f");
        var outcome = parser.parseRecovering(lets.language(), lexed.tokens(), "f", 2);
        assertEquals(2, outcome.diagnostics().size());
        assertFalse(outcome.succeeded());
    }

    @Test
    void textThatCannotBeTokenizedIsReportedAndDoesNotCauseKnockOnErrors() {
        ParseReport report = calc.check("1 + abc", "f");
        assertEquals(List.of("f(1:5): Syntax Error: 'abc'"), messages(report));
        assertEquals(Diagnostic.Kind.INVALID_TOKEN, report.diagnostics().get(0).kind());

        ParseReport both = calc.check("1 + abc\n2 3", "f");
        assertEquals(2, both.diagnostics().size(), messages(both).toString());
        assertEquals(Diagnostic.Kind.UNEXPECTED_TOKEN, both.diagnostics().get(1).kind());
    }

    @Test
    void anUnterminatedCommentIsReportedWhereItStarted() {
        GoldEngine grm = GoldEngine.fromCgt(TestLanguages.lang("grm.cgt"));
        ParseReport report = grm.check("\"Name\" = 'x'\n!* never closed", "g.grm");
        Diagnostic d = report.diagnostics().get(0);
        assertEquals(Diagnostic.Kind.UNTERMINATED, d.kind());
        assertEquals(2, d.span().line());
        assertEquals(1, d.span().column());
    }

    // ---- text and JSON ----------------------------------------------------------------------------

    @Test
    void longListsOfExpectedTokensAreShortenedOnlyOnRequest() {
        Diagnostic d = calc.check("1 2", "f").diagnostics().get(0);
        assertEquals("f(1:3): Unexpected Number: '2'. Expected: ')', '*', '+', ... (3 more)",
                new TextDiagnosticRenderer(3).render(d));
        assertEquals("f(1:3): Unexpected Number: '2'. Expected: ')', '*', '+', '-', '/', end of input",
                new TextDiagnosticRenderer(0).render(d));
        assertEquals(6, d.expected().size(), "the diagnostic itself always has the whole list");
    }

    @Test
    void jsonHasPositionsExpectedTokensAndTheSuggestion() {
        ParseReport report = calc.check("10 + / 20", "f.calc");
        String json = new JsonDiagnosticRenderer().render(report.diagnostics());
        assertEquals("{\"diagnostics\":[{\"severity\":\"error\",\"code\":\"unexpected-token\","
                + "\"message\":\"Unexpected /: '/'. Expected: '(', '-', Number\",\"file\":\"f.calc\","
                + "\"line\":1,\"column\":6,\"endLine\":1,\"endColumn\":7,\"offset\":5,\"endOffset\":6,"
                + "\"range\":{\"start\":{\"line\":0,\"character\":5},\"end\":{\"line\":0,\"character\":6}},"
                + "\"found\":\"/\",\"expected\":[\"'('\",\"'-'\",\"Number\"],"
                + "\"suggestion\":{\"action\":\"delete\",\"text\":\"/\",\"line\":1,\"column\":6,\"endLine\":1,"
                + "\"endColumn\":7,\"offset\":5,\"endOffset\":6,\"description\":\"remove `/`\"}}],"
                + "\"errorCount\":1,\"warningCount\":0}\n", json);
    }

    @Test
    void jsonEscapesQuotesAndControlCharacters() {
        ParseReport report = calc.check("1 + \"\u0001\t\\", "f\"x");
        String json = new JsonDiagnosticRenderer().render(report.diagnostics());
        assertTrue(json.contains("\"file\":\"f\\\"x\""), json);
        assertTrue(json.contains("\"found\":\"\\\"\\u0001\""), json);
        assertTrue(json.contains("\"found\":\"\\\\\""), json);
    }

    @Test
    void jsonWithoutProblemsIsAnEmptyList() {
        assertEquals("{\"diagnostics\":[],\"errorCount\":0,\"warningCount\":0}\n",
                new JsonDiagnosticRenderer().render(List.of()));
        String pretty = new JsonDiagnosticRenderer(true).render(calc.check("1 +", "f").diagnostics());
        assertTrue(pretty.contains("\n  \"diagnostics\": [\n    {\n      \"severity\": \"error\""), pretty);
    }

    // ---- rich -------------------------------------------------------------------------------------

    @Test
    void aMissingSemicolonIsShownLikeACompilerWouldShowIt() {
        String source = "let f = Foo { x: y }\n\nprint(f);\n";
        ParseReport report = lets.check(source, "src/main.lets");
        assertEquals(String.join("\n",
                "error: expected `)` or `;`, found `print`",
                " --> src/main.lets:1:21",
                "  |",
                "1 | let f = Foo { x: y }",
                "  |                     ^ help: add `;` here",
                "2 |",
                "3 | print(f);",
                "  | ----- unexpected token",
                "",
                "error: aborting due to 1 previous error",
                ""), new RichDiagnosticRenderer(source).render(report.diagnostics()));
    }

    @Test
    void aTokenToDeleteIsUnderlinedWithTheSuggestionBelow() {
        String source = "10 + / 20";
        assertEquals(String.join("\n",
                "error: expected `(`, `-` or Number, found `/`",
                " --> f:1:6",
                "  |",
                "1 | 10 + / 20",
                "  |      ^ unexpected token",
                "  |",
                "  = help: remove `/`",
                ""), new RichDiagnosticRenderer(source).render(calc.check(source, "f").diagnostics().get(0)));
    }

    @Test
    void theEndOfTheInputIsMarkedAfterTheLastCharacter() {
        String source = "(1 + 2";
        assertEquals(String.join("\n",
                "error: expected `)`, `+` or `-`, found end of input",
                " --> f:1:7",
                "  |",
                "1 | (1 + 2",
                "  |       ^ unexpected end of input",
                "  |",
                "  = help: add `)` here",
                ""), new RichDiagnosticRenderer(source).render(calc.check(source, "f").diagnostics().get(0)));
    }

    @Test
    void lineNumbersAreAlignedFarApartLabelsAreElidedAndTabsAreExpanded() {
        String source = "let a = 1;\n".repeat(8) + "let x = 5\n" + "\n".repeat(4) + "\tprint(x);\n";
        ParseReport report = lets.check(source, "f");
        String rich = new RichDiagnosticRenderer(source).render(report.diagnostics().get(0));
        assertTrue(rich.contains(" --> f:9:10\n"), rich);
        assertTrue(rich.contains(" 9 | let x = 5\n   |          ^ help: add `;` here\n...\n14 |     print(x);\n   |     ----- unexpected token\n"),
                rich);
    }

    @Test
    void windowsLineEndingsAreHandled() {
        String source = "let x = 5\r\nprint(x);\r\n";
        ParseReport report = lets.check(source, "f");
        String rich = new RichDiagnosticRenderer(source).render(report.diagnostics().get(0));
        assertTrue(rich.contains("1 | let x = 5\n  |          ^ help: add `;` here\n2 | print(x);\n  | ----- unexpected token\n"), rich);
        assertFalse(rich.contains("\r"), rich);
    }

    @Test
    void invalidTextIsUnderlined() {
        String source = "1 + abc";
        String rich = new RichDiagnosticRenderer(source).render(calc.check(source, "f").diagnostics());
        assertTrue(rich.contains("1 | 1 + abc\n  |     ^^^ invalid token\n"), rich);
    }
}
