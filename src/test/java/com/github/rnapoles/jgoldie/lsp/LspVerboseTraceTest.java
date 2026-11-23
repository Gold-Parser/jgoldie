package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LspVerboseTraceTest {

    @Test
    void verboseLogsEveryReceivedAndSentMessage() {
        LspSession s = new LspSession();
        s.verbose = true;
        s.initialize();
        s.open("<A> ::= x\n");
        s.run();
        assertTrue(s.log.contains("<- initialize (id 1)"), s.log);
        assertTrue(s.log.contains("-> response (id 1)"), s.log);
        assertTrue(s.log.contains("<- textDocument/didOpen"), s.log);
        assertTrue(s.log.contains("-> textDocument/publishDiagnostics"), s.log);
    }

    @Test
    void quietModeLogsNothing() {
        LspSession s = new LspSession();
        s.initialize();
        s.run();
        assertEquals("", s.log);
    }
}
