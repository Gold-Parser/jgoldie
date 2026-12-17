package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.tools.LspCommand;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Entry point of the language server jar: {@code java -jar jgoldie-lsp.jar [--host h --port p] [--verbose]}. The options
 * are those of {@code jgoldie lsp}. Nothing but protocol messages may go to standard output, so {@code System.out} is
 * pointed at standard error before anything else runs and logs go there.
 */
public final class LspMain {
    private LspMain() {}

    public static void main(String[] args) {
        if (List.of(args).contains("--version")) {
            System.out.println("jgoldie-lsp " + GoldieInfo.VERSION);
            return;
        }
        PrintStream protocolOut = new PrintStream(new FileOutputStream(FileDescriptor.out), false);
        PrintStream log = new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8);
        System.setOut(log);
        // --help is printed on the protocol stream by the command, which is right: nobody is speaking LSP yet.
        int code = new LspCommand().run(List.of(args), protocolOut, log);
        protocolOut.flush();
        System.exit(code);
    }
}
