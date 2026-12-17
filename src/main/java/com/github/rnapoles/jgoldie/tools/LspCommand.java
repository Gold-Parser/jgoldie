package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.lsp.HighlightColors;
import com.github.rnapoles.jgoldie.lsp.LspBanner;
import com.github.rnapoles.jgoldie.lsp.LspLauncher;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.List;

/** Starts the language server for {@code .grm} files, on standard input/output (default) or on a TCP port. */
public final class LspCommand implements Command {

    private static final String HELP = """
            Starts the language server for GOLD grammar (.grm) files: squiggles for compile errors,
            go to definition, references, rename, completion and syntax highlighting (semantic tokens).
            See docs/lsp-server.md.

            Usage: jgoldie lsp [options]

            Examples:
              jgoldie lsp                           Talk LSP on standard input / output (what editors start)
              jgoldie lsp --port 2087               Listen on 127.0.0.1:2087 for an editor to connect to
              jgoldie lsp --host 0.0.0.0 --port 2087 --verbose
              jgoldie lsp --colors docs/goldie-lsp-colors.properties --print-theme vscode

            Options:
              --help, /?       Displays this help screen
              --stdio          Use standard input / output (the default when --port is not given)
              --host <name>    Address to listen on with --port (default: 127.0.0.1, this computer only)
              --port <number>  Listen for a TCP client on this port instead of using standard input / output;
                               0 picks a free port, which is printed. One client at a time; the server keeps
                               listening after a client leaves.
              -v, --verbose    Print a banner (version, Java, OS, process, transport, host, port) and trace
                               every message and connection. Goes to standard error, so it never disturbs
                               the protocol on standard output.
              --colors <file>  Properties file with the highlight colour of each kind of text, as HTML hex colours
                               (see docs/goldie-lsp-colors.properties). Missing entries keep their defaults.
              --print-theme <editor>
                               Do not start the server: print the editor settings (vscode or neovim) that
                               apply the colours to the server's highlighting, and exit.
              --language-id <id>
                               Language id / filetype of .grm files in the printed settings (default: grm).

            Without --verbose a TCP server prints one line, "listening on <host>:<port>", to standard error.
            With --host 0.0.0.0 anyone who can reach the port can talk to the server (it has no authentication);
            only do that on a trusted network.
            """;

    @Override public String name() { return "lsp"; }
    @Override public String summary() { return "Start the language server for .grm files (stdio or TCP)"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        Options options;
        try {
            options = new Options().flag("help", null).flag("stdio", null).value("host", null).value("port", null)
                    .flag("verbose", "-v").value("colors", null).value("print-theme", null)
                    .value("language-id", null).parse(args);
        } catch (Options.UsageException e) {
            return ToolSupport.usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            out.println(GoldieInfo.header("Language Server"));
            out.println();
            out.print(HELP);
            return 0;
        }
        if (!options.positionals().isEmpty()) {
            return ToolSupport.usageError(err, "Unexpected argument: " + options.positionals().get(0));
        }
        HighlightColors colors = HighlightColors.defaults();
        if (options.isSet("colors")) {
            Path file = Path.of(options.get("colors", ""));
            try {
                colors = HighlightColors.load(file);
            } catch (IOException e) {
                err.println("Cannot read the colours file " + file + ": " + e.getMessage());
                return 1;
            }
            for (String warning : colors.warnings()) {
                err.println(file + ": " + warning);
            }
        }
        if (options.isSet("print-theme")) {
            try {
                out.print(com.github.rnapoles.jgoldie.lsp.ThemePrinter.print(options.get("print-theme", ""), colors,
                        options.isSet("language-id") ? options.get("language-id", "") : "grm"));
                return 0;
            } catch (IllegalArgumentException e) {
                return ToolSupport.usageError(err, e.getMessage());
            }
        }
        boolean tcp = options.isSet("port");
        if (options.isSet("stdio") && (tcp || options.isSet("host"))) {
            return ToolSupport.usageError(err, "--stdio cannot be combined with --host or --port.");
        }
        if (options.isSet("host") && !tcp) {
            return ToolSupport.usageError(err, "--host needs --port.");
        }
        boolean verbose = options.isSet("verbose");
        try {
            if (!tcp) {
                if (verbose) {
                    err.println(LspBanner.text(null, 0));
                    err.flush();
                }
                // The protocol owns 'out' here; everything else goes to 'err'.
                return LspLauncher.serveStreams(System.in, out, err, verbose, colors);
            }
            int port;
            try {
                port = Integer.parseInt(options.get("port", ""));
            } catch (NumberFormatException e) {
                return ToolSupport.usageError(err, "--port needs a whole number from 0 to 65535.");
            }
            if (port < 0 || port > 65535) {
                return ToolSupport.usageError(err, "--port needs a whole number from 0 to 65535.");
            }
            return serveTcp(options.get("host", "127.0.0.1"), port, verbose, err, colors);
        } catch (IOException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private static int serveTcp(String host, int port, boolean verbose, PrintStream err, HighlightColors colors)
            throws IOException {
        InetSocketAddress address = new InetSocketAddress(host, port);
        if (address.isUnresolved()) {
            err.println("Cannot resolve host '" + host + "'.");
            return 1;
        }
        try (ServerSocket server = new ServerSocket()) {
            server.setReuseAddress(true);
            try {
                server.bind(address);
            } catch (IOException e) {
                err.println("Cannot listen on " + host + ":" + port + ": " + e.getMessage());
                return 1;
            }
            int bound = server.getLocalPort();
            if (verbose) {
                err.println(LspBanner.text(host, bound));
            }
            err.println("Goldie language server listening on " + host + ":" + bound);
            err.flush();
            LspLauncher.serveSockets(server, err, verbose, 0, colors);
            return 0;
        }
    }
}
