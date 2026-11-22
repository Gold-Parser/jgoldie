package com.github.rnapoles.jgoldie.tools;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * Makes the console show UTF-8 text (the tree drawings, accented letters in messages). Java encodes in the
 * console's code page or in UTF-8 depending on the JDK and its settings, while the Windows console decodes in
 * its own code page (437, 850, 1252...), so box-drawing characters came out as garbage in cmd.exe. The output
 * is therefore always written as UTF-8 and, on a Windows console, the console is switched to code page 65001
 * while the program runs and switched back afterwards.
 */
final class ConsoleEncoding implements AutoCloseable {

    private static final int UTF8_CODE_PAGE = 65001;

    private final PrintStream out;
    private final PrintStream err;
    private final String previousCodePage;

    private ConsoleEncoding() {
        this.previousCodePage = isWindowsConsole() ? switchToUtf8() : null;
        this.out = new PrintStream(new FileOutputStream(FileDescriptor.out), false, StandardCharsets.UTF_8);
        this.err = new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8);
    }

    static ConsoleEncoding open() {
        return new ConsoleEncoding();
    }

    PrintStream out() {
        return out;
    }

    PrintStream err() {
        return err;
    }

    @Override
    public void close() {
        out.flush();
        err.flush();
        if (previousCodePage != null) {
            chcp(previousCodePage);
        }
    }

    private static boolean isWindowsConsole() {
        return System.getProperty("os.name", "").toLowerCase().contains("windows") && System.console() != null;
    }

    /** Switches the console to UTF-8; returns the code page to restore, or null if nothing was changed. */
    private static String switchToUtf8() {
        String current = chcp(null);
        if (current == null || current.equals(String.valueOf(UTF8_CODE_PAGE))) {
            return null;
        }
        return chcp(String.valueOf(UTF8_CODE_PAGE)) == null ? null : current;
    }

    /** Runs {@code chcp [page]}; returns the code page it reports, or null if that failed. */
    private static String chcp(String page) {
        try {
            ProcessBuilder builder = page == null ? new ProcessBuilder("cmd", "/c", "chcp")
                    : new ProcessBuilder("cmd", "/c", "chcp", page);
            builder.redirectInput(ProcessBuilder.Redirect.INHERIT);
            builder.redirectErrorStream(true);
            Process process = builder.start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.US_ASCII);
            if (process.waitFor() != 0) {
                return null;
            }
            String digits = output.replaceAll("[^0-9]", " ").trim();
            if (digits.isEmpty()) {
                return page;
            }
            String[] words = digits.split("\\s+");
            return words[words.length - 1];
        } catch (IOException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }
}
