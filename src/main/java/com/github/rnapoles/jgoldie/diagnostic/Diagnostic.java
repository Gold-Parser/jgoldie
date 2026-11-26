package com.github.rnapoles.jgoldie.diagnostic;

import com.github.rnapoles.jgoldie.token.SourceSpan;
import java.util.List;
import java.util.Objects;

/**
 * One problem found in a source file: what is wrong, where, and (for a syntax error) what the parser would
 * have accepted instead. A diagnostic is plain data; {@link DiagnosticRenderer}s turn it into text, JSON or a
 * source excerpt with underlines.
 *
 * @param severity   how serious it is
 * @param kind       what sort of problem it is (stable, for tools)
 * @param message    the problem in one line, without the position: {@code Unexpected /: '/'. Expected: '(', '-', Number}
 * @param span       the offending text (for end of input, an empty span at the end of the file)
 * @param found      the offending text itself; empty at the end of the input
 * @param expected   everything the parser's table would have accepted here, such as {@code '('}, {@code Number} or
 *                   {@code end of input}, sorted; empty if the problem is not about a token the parser met
 * @param suggestion a way to repair it that lets the parse continue, or {@code null}
 */
public record Diagnostic(
        Severity severity, Kind kind, String message, SourceSpan span, String found,
        List<String> expected, Suggestion suggestion) {

    public enum Severity {
        ERROR("error"), WARNING("warning");

        private final String label;

        Severity(String label) {
            this.label = label;
        }

        /** Lower case name, as shown in messages and JSON. */
        public String label() {
            return label;
        }
    }

    public enum Kind {
        /** Text the lexer could not tokenize. */
        INVALID_TOKEN("invalid-token"),
        /** A token the parser has no action for. */
        UNEXPECTED_TOKEN("unexpected-token"),
        /** The input ended where the parser needed more. */
        UNEXPECTED_EOF("unexpected-eof"),
        /** The input ended inside something unfinished, such as a block comment. */
        UNTERMINATED("unterminated"),
        /** A problem the grammar compiler found in a grammar that is syntactically correct. */
        GRAMMAR("grammar"),
        /** A terminal that no rule uses (lint). */
        UNUSED_TERMINAL("unused-terminal"),
        /** A non-terminal that cannot be reached from the start symbol (lint). */
        UNREACHABLE_NONTERMINAL("unreachable-nonterminal"),
        /** A non-terminal that derives no sentence of terminals (lint). */
        NON_PRODUCTIVE_NONTERMINAL("non-productive-nonterminal"),
        /** A non-terminal that can derive itself as its own first symbol (lint). */
        LEFT_RECURSION("left-recursion"),
        /** A rule the parser table never reduces (lint). */
        UNREDUCED_RULE("unreduced-rule"),
        /** An LALR shift/reduce or reduce/reduce conflict, with the shortest input that causes it (lint). */
        CONFLICT("conflict");

        private final String code;

        Kind(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }
    }

    /** A repair: insert {@code text} at {@code at}, or delete the text of {@code at}. */
    public record Suggestion(Action action, String text, SourceSpan at) {
        public enum Action { INSERT, DELETE }

        /** The suggestion in words, such as {@code add `;` here} or {@code remove `/`}. */
        public String describe() {
            return switch (action) {
                case INSERT -> "add `" + text + "` here";
                case DELETE -> "remove `" + text + "`";
            };
        }
    }

    public Diagnostic {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(span, "span");
        found = found == null ? "" : found;
        expected = List.copyOf(expected);
    }

    public boolean isError() {
        return severity == Severity.ERROR;
    }

    public String file() {
        return span.file();
    }

    /** Short text form: {@code file(line:column): message}, like the messages of the parser's exceptions. */
    @Override
    public String toString() {
        return new TextDiagnosticRenderer().render(this);
    }
}
