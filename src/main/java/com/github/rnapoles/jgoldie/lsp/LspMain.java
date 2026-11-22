package com.github.rnapoles.jgoldie.lsp;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * Starts the grammar language server on standard input and output. Nothing but protocol messages may go to standard
 * output, so {@code System.out} is pointed at standard error before anything else runs and logs go there.
 */
public final class LspMain {
    private LspMain() {}

    public static void main(String[] args) throws IOException {
        for (String arg : args) {
            if (arg.equals("--version")) {
                System.out.println("goldie-lsp " + com.github.rnapoles.jgoldie.GoldieInfo.VERSION);
                return;
            }
            if (arg.equals("--help") || arg.equals("-h")) {
                System.out.println("Usage: java -jar goldie-lsp.jar [--stdio]\n"
                        + "Language server for GOLD .grm files; talks LSP over standard input/output.");
                return;
            }
            // --stdio is accepted (some clients always pass it) and is the only transport.
        }
        var protocolOut = new FileOutputStream(FileDescriptor.out);
        PrintStream log = new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8);
        System.setOut(log);
        int code = new LspServer(new LspTransport(System.in, protocolOut), log).run();
        System.exit(code);
    }
}
