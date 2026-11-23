package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.tools.GoldieCli;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class LspCommandOptionsTest {

    private record Outcome(int code, String out, String err) {}

    private static Outcome run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        List<String> all = new java.util.ArrayList<>(List.of("lsp"));
        all.addAll(List.of(args));
        int code = GoldieCli.standard().run(all, new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Outcome(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    @Test
    void helpDescribesTheOptions() {
        Outcome r = run("--help");
        assertEquals(0, r.code());
        assertTrue(r.out().contains("--host") && r.out().contains("--port") && r.out().contains("--verbose"), r.out());
    }

    @Test
    void hostWithoutPortIsRefused() {
        Outcome r = run("--host", "localhost");
        assertEquals(1, r.code());
        assertTrue(r.err().contains("--host needs --port"), r.err());
    }

    @Test
    void stdioCannotBeCombinedWithAPort() {
        assertEquals(1, run("--stdio", "--port", "2087").code());
    }

    @Test
    void portMustBeANumber() {
        assertEquals(1, run("--port", "abc").code());
    }

    @Test
    void portMustBeInRange() {
        assertEquals(1, run("--port", "70000").code());
    }

    @Test
    void unexpectedArgumentIsRefused() {
        assertEquals(1, run("somefile.grm").code());
    }

    @Test
    void aPortThatIsAlreadyTakenIsReportedNotThrown() throws Exception {
        try (java.net.ServerSocket taken = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
            Outcome r = run("--port", Integer.toString(taken.getLocalPort()));
            assertEquals(1, r.code());
            assertTrue(r.err().contains("Cannot listen"), r.err());
        }
    }
}
