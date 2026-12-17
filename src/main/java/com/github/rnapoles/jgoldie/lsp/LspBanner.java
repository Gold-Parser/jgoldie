package com.github.rnapoles.jgoldie.lsp;

import com.github.rnapoles.jgoldie.GoldieInfo;

/** The text the server shows about itself with {@code --verbose}. It goes to standard error, never to the protocol stream. */
public final class LspBanner {
    private LspBanner() {}

    /**
     * @param host null for the standard input/output transport
     * @param port the port actually bound (for TCP), ignored when {@code host} is null
     */
    public static String text(String host, int port) {
        boolean tcp = host != null;
        StringBuilder sb = new StringBuilder(GoldieInfo.header("Language Server for GOLD grammars (.grm)"));
        sb.append(System.lineSeparator()).append(System.lineSeparator());
        line(sb, "Server", "jgoldie-lsp " + GoldieInfo.VERSION);
        line(sb, "Transport", tcp ? "tcp" : "stdio");
        if (tcp) {
            line(sb, "Host", host);
            line(sb, "Port", Integer.toString(port));
            line(sb, "Listening", host + ":" + port);
        }
        line(sb, "Java", System.getProperty("java.version") + " (" + System.getProperty("java.vendor", "?") + ")");
        line(sb, "OS", System.getProperty("os.name") + " " + System.getProperty("os.version")
                + " (" + System.getProperty("os.arch") + ")");
        line(sb, "Process", "pid " + ProcessHandle.current().pid());
        line(sb, "Directory", System.getProperty("user.dir"));
        line(sb, "Features", "diagnostics, definition, references, rename, completion, semantic tokens");
        line(sb, "Sync", "full text, UTF-16 positions");
        return sb.toString();
    }

    private static void line(StringBuilder sb, String label, String value) {
        sb.append(String.format("  %-10s: %s%n", label, value));
    }
}
