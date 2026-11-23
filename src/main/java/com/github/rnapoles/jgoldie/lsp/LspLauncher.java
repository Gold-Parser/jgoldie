package com.github.rnapoles.jgoldie.lsp;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Runs {@link LspServer} on standard input/output or on a TCP socket.
 *
 * <p><b>Decision:</b> a TCP server handles one client at a time and keeps listening after a client disconnects or
 * sends {@code exit}, because an editor that reconnects expects the same port. Each connection gets a fresh server,
 * so no state leaks between sessions. Stop the process to stop listening.
 */
public final class LspLauncher {
    private LspLauncher() {}

    /** Serves one session on the given streams. @return the exit code the protocol asks for */
    public static int serveStreams(InputStream in, OutputStream out, PrintStream log, boolean verbose) throws IOException {
        return serveStreams(in, out, log, verbose, HighlightColors.defaults());
    }

    /** Like {@link #serveStreams(InputStream, OutputStream, PrintStream, boolean)} with the highlight colours to report. */
    public static int serveStreams(InputStream in, OutputStream out, PrintStream log, boolean verbose,
                                   HighlightColors colors) throws IOException {
        return new LspServer(new LspTransport(in, out), log, verbose, colors).run();
    }

    /**
     * Accepts connections one after another.
     *
     * @param maxSessions stop after this many connections; 0 means never stop
     * @return the number of sessions served
     */
    public static int serveSockets(ServerSocket server, PrintStream log, boolean verbose, int maxSessions)
            throws IOException {
        return serveSockets(server, log, verbose, maxSessions, HighlightColors.defaults());
    }

    /** Like {@link #serveSockets(ServerSocket, PrintStream, boolean, int)} with the highlight colours to report. */
    public static int serveSockets(ServerSocket server, PrintStream log, boolean verbose, int maxSessions,
                                   HighlightColors colors) throws IOException {
        int sessions = 0;
        while (maxSessions == 0 || sessions < maxSessions) {
            Socket client;
            try {
                client = server.accept();
            } catch (java.net.SocketException e) {
                if (server.isClosed()) {
                    break;
                }
                throw e;
            }
            sessions++;
            if (verbose) {
                log.println("[session " + sessions + "] client connected from " + client.getRemoteSocketAddress());
            }
            try (Socket socket = client) {
                int code = serveStreams(socket.getInputStream(), socket.getOutputStream(), log, verbose, colors);
                if (verbose) {
                    log.println("[session " + sessions + "] ended with exit code " + code);
                }
            } catch (IOException e) {
                log.println("[session " + sessions + "] connection error: " + e.getMessage());
            }
        }
        return sessions;
    }
}
