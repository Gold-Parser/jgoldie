package com.github.rnapoles.jgoldie.lsp;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** The base protocol: JSON messages framed by a {@code Content-Length} header, over a pair of streams. */
public final class LspTransport {
    private final InputStream in;
    private final OutputStream out;

    public LspTransport(InputStream in, OutputStream out) {
        this.in = in.markSupported() ? in : new java.io.BufferedInputStream(in);
        this.out = out;
    }

    /** @return the next message's JSON text, or null at the end of the input */
    public String read() throws IOException {
        int length = -1;
        while (true) {
            String line = readHeaderLine();
            if (line == null) {
                return null;
            }
            if (line.isEmpty()) {
                if (length >= 0) {
                    break;
                }
                continue; // stray blank line before any header
            }
            int colon = line.indexOf(':');
            if (colon > 0 && line.substring(0, colon).trim().toLowerCase(Locale.ROOT).equals("content-length")) {
                try {
                    length = Integer.parseInt(line.substring(colon + 1).trim());
                } catch (NumberFormatException e) {
                    throw new IOException("Bad Content-Length header: " + line);
                }
            }
        }
        byte[] body = in.readNBytes(length);
        if (body.length < length) {
            return null;
        }
        return new String(body, StandardCharsets.UTF_8);
    }

    /** True if more input is already waiting, so the server can skip work that a newer message makes stale. */
    public boolean hasBufferedInput() {
        try {
            return in.available() > 0;
        } catch (IOException e) {
            return false;
        }
    }

    public synchronized void write(String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        out.write(("Content-Length: " + body.length + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    private String readHeaderLine() throws IOException {
        ByteArrayOutputStream line = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) >= 0) {
            if (b == '\n') {
                String s = line.toString(StandardCharsets.US_ASCII);
                return s.endsWith("\r") ? s.substring(0, s.length() - 1) : s;
            }
            line.write(b);
        }
        return line.size() == 0 ? null : line.toString(StandardCharsets.US_ASCII);
    }
}
