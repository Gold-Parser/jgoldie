package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LspSocketServerTest {

    /** Connects, runs initialize / shutdown / exit and returns the responses. */
    private static List<Map<String, Object>> converse(int port) throws IOException {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
            socket.setSoTimeout(10_000);
            LspTransport t = new LspTransport(socket.getInputStream(), socket.getOutputStream());
            t.write(Json.write(Json.obj("jsonrpc", "2.0", "id", 1, "method", "initialize", "params", Json.obj())));
            Map<String, Object> first = Json.asObject(Json.parse(t.read()));
            t.write(Json.write(Json.obj("jsonrpc", "2.0", "id", 2, "method", "shutdown")));
            Map<String, Object> second = Json.asObject(Json.parse(t.read()));
            t.write(Json.write(Json.obj("jsonrpc", "2.0", "method", "exit")));
            return List.of(first, second);
        }
    }

    private static Thread serve(ServerSocket server, int sessions, ByteArrayOutputStream log) {
        Thread thread = new Thread(() -> {
            try {
                LspLauncher.serveSockets(server, new PrintStream(log, true, StandardCharsets.UTF_8), true, sessions);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        thread.start();
        return thread;
    }

    @Test
    void aClientCanInitializeAndShutDownOverTcp() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            ByteArrayOutputStream log = new ByteArrayOutputStream();
            Thread thread = serve(server, 1, log);
            List<Map<String, Object>> r = converse(server.getLocalPort());
            thread.join(10_000);
            assertEquals("goldie-lsp", Json.string(r.get(0), "result", "serverInfo", "name"));
            assertTrue(r.get(1).containsKey("result"));
            assertTrue(log.toString(StandardCharsets.UTF_8).contains("ended with exit code 0"));
        }
    }

    @Test
    void theServerAcceptsAnotherClientAfterTheFirstLeaves() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread thread = serve(server, 2, new ByteArrayOutputStream());
            converse(server.getLocalPort());
            List<Map<String, Object>> second = converse(server.getLocalPort());
            thread.join(10_000);
            // a fresh server per connection: initialize works again instead of "already initialized"
            assertTrue(second.get(0).containsKey("result"), second.get(0).toString());
        }
    }

    @Test
    void closingTheListeningSocketStopsTheLoop() throws Exception {
        ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Thread thread = serve(server, 0, new ByteArrayOutputStream());
        server.close();
        thread.join(10_000);
        assertTrue(!thread.isAlive());
    }
}
