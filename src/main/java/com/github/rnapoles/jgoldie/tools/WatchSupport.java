package com.github.rnapoles.jgoldie.tools;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * What {@code lex} and {@code parse} share for live mode: finding the test cases in a folder, and re-running a
 * job whenever one of the files it depends on changes.
 *
 * <p>Changes are found by polling modification times and sizes, which works the same on every platform and file
 * system. The poll interval is {@value #DEFAULT_INTERVAL_MS} ms; the {@code goldie.watch.interval} system property
 * changes it and {@code goldie.watch.max-runs} stops after that many runs (both exist for tests).
 */
final class WatchSupport {
    static final String INTERVAL_PROPERTY = "goldie.watch.interval";
    static final String MAX_RUNS_PROPERTY = "goldie.watch.max-runs";
    static final long DEFAULT_INTERVAL_MS = 300;

    private WatchSupport() {}

    /**
     * The test cases in a folder and its subfolders, sorted by path. Hidden files and the files {@code parse} itself
     * writes (names containing {@code .pt.} or {@code .tk.}) are left out; {@code extension}, if not empty, keeps only
     * files with that extension (with or without the dot, any case).
     */
    static List<Path> testCases(Path folder, String extension) {
        String wanted = extension.isEmpty() ? "" : (extension.startsWith(".") ? extension : "." + extension)
                .toLowerCase(Locale.ROOT);
        try (Stream<Path> walk = Files.walk(folder)) {
            return walk.filter(Files::isRegularFile)
                    .filter(p -> !p.getFileName().toString().startsWith("."))
                    .filter(p -> !isGenerated(p))
                    .filter(p -> wanted.isEmpty() || p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(wanted))
                    .sorted(Comparator.comparing(Path::toString))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static boolean isGenerated(Path file) {
        String name = file.getFileName().toString();
        return name.contains(".pt.") || name.contains(".tk.");
    }

    /** Modification time and size of every file, or "missing"; two snapshots are equal if nothing changed. */
    static Map<Path, String> snapshot(Collection<Path> files) {
        Map<Path, String> result = new TreeMap<>();
        for (Path file : files) {
            String state;
            try {
                state = Files.getLastModifiedTime(file).toMillis() + ":" + Files.size(file);
            } catch (IOException e) {
                state = "missing";
            }
            result.put(file, state);
        }
        return result;
    }

    /**
     * Runs the job, then again each time a watched file changes, until interrupted. The files to watch are asked
     * for after every run (a run may find a new language file) and on every poll (a folder may get a new test case).
     *
     * @return the exit code of the last run
     */
    static int watch(IntSupplier job, Supplier<? extends Collection<Path>> watched, PrintStream out) {
        long interval = Long.getLong(INTERVAL_PROPERTY, DEFAULT_INTERVAL_MS);
        long maxRuns = Long.getLong(MAX_RUNS_PROPERTY, 0);
        int code = 0;
        long runs = 0;
        while (true) {
            code = job.getAsInt();
            runs++;
            if (maxRuns > 0 && runs >= maxRuns) {
                return code;
            }
            Map<Path, String> before = snapshot(watched.get());
            out.println("Watching " + before.size() + " file(s) for changes. Press Ctrl+C to stop.");
            out.flush();
            try {
                while (snapshot(watched.get()).equals(before)) {
                    Thread.sleep(interval);
                }
                Thread.sleep(interval / 3); // let an editor finish writing
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return code;
            }
            out.println();
            out.println("--- change detected, running again ---");
        }
    }
}
