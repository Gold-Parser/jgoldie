package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class LspTransportReadingTest {

    private static LspTransport transport(String input) {
        return new LspTransport(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                new ByteArrayOutputStream());
    }

    @Test
    void readsTwoFramedMessagesInOrder() throws IOException {
        LspTransport t = transport("Content-Length: 2\r\n\r\n{}Content-Length: 5\r\n\r\n[1,2]");
        assertEquals("{}", t.read());
        assertEquals("[1,2]", t.read());
        assertNull(t.read());
    }

    @Test
    void countsLengthInBytesNotCharacters() throws IOException {
        assertEquals("\"é\"", transport("Content-Length: 4\r\n\r\n\"é\"").read());
    }

    @Test
    void ignoresOtherHeadersAndHeaderCase() throws IOException {
        assertEquals("{}", transport("content-length: 2\r\nContent-Type: x\r\n\r\n{}").read());
    }

    @Test
    void rejectsABadLength() {
        assertThrows(IOException.class, () -> transport("Content-Length: x\r\n\r\n").read());
    }

    @Test
    void returnsNullWhenTheBodyIsCutShort() throws IOException {
        assertNull(transport("Content-Length: 10\r\n\r\n{}").read());
    }
}
