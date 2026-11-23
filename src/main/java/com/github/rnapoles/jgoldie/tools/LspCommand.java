package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.lsp.LspBanner;
import com.github.rnapoles.jgoldie.lsp.LspLauncher;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.List;

/** Starts the language server for {@code .grm} files, on standard input/output (default) or on a TCP port. */
public final class LspCommand implements Command {

    private static final String HELP = """
            Starts the language server for GOLD grammar (.grm) files: squiggles for compile errors,
            go to definition, references, rename and completion. See docs/lsp-server.md.

            Usage: goldie lsp [options]

            Examples:
              goldie lsp                           Talk LSP on standard input / output (what editors start)
              goldie lsp --port 2087               Listen on 127.0.0.1:2087 for an editor to connect to
              goldie lsp --host 0.0.0.0 --port 2087 --verbose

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
                    .flag("verbose", "-v").parse(args);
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
                return LspLauncher.serveStreams(System.in, out, err, verbose);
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
            return serveTcp(options.get("host", "127.0.0.1"), port, verbose, err);
        } catch (IOException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private static int serveTcp(String host, int port, boolean verbose, PrintStream err) throws IOException {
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
            LspLauncher.serveSockets(server, err, verbose, 0);
            return 0;
        }
    }
}
