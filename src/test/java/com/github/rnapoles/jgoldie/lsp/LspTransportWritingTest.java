package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class LspTransportWritingTest {

    @Test
    void framesWithTheByteLengthOfTheBody() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        new LspTransport(new ByteArrayInputStream(new byte[0]), out).write("\"é\"");
        assertEquals("Content-Length: 4\r\n\r\n\"é\"", out.toString(StandardCharsets.UTF_8));
    }
}
