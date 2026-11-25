package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The {@code lint}, {@code lintInclude} and {@code lintSkip} initialization options. */
class LspLintOptionsTest {

    private static final String UNUSED = "\"Start Symbol\" = <A>\nX = 'x'\n<A> ::= <A> X | X\nY = 'y'\n";

    private static List<String> codes(Map<String, Object> options) {
        LspSession s = new LspSession();
        s.request("initialize", Json.obj("initializationOptions", options));
        s.notify("initialized", Json.obj());
        s.open(UNUSED);
        List<?> diagnostics = (List<?>) Json.get(LspSession.published(s.run()).get(0), "params", "diagnostics");
        return diagnostics.stream().map(d -> Json.string(d, "code")).sorted().toList();
    }

    @Test
    void lintIsOnWithoutOptions() {
        assertEquals(List.of("unused-terminal"), codes(Json.obj()));
    }

    @Test
    void lintFalseTurnsAllLintWarningsOff() {
        assertEquals(List.of(), codes(Json.obj("lint", false)));
    }

    @Test
    void lintSkipLeavesOutNamedChecks() {
        assertEquals(List.of(), codes(Json.obj("lintSkip", List.of("unused-terminal"))));
    }

    @Test
    void lintIncludeAddsLeftRecursion() {
        assertEquals(List.of("left-recursion", "unused-terminal"), codes(Json.obj("lintInclude", List.of("left-recursion"))));
    }
}
