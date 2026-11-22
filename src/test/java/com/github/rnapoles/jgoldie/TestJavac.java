package com.github.rnapoles.jgoldie;

import com.github.rnapoles.jgoldie.model.Language;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * Compiles generated Java source with the JDK's compiler and loads the result, so tests can check that generated
 * code really compiles and does what it should. The generated code may use Goldie's own classes.
 */
public final class TestJavac implements AutoCloseable {
    private final Path directory;
    private final URLClassLoader loader;

    private TestJavac(Path directory, URLClassLoader loader) {
        this.directory = directory;
        this.loader = loader;
    }

    /**
     * @param sources the text of each compilation unit by its top-level class name (the file is {@code <name>.java})
     * @throws AssertionError with the compiler's messages if the code does not compile
     */
    public static TestJavac compile(Map<String, String> sources) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new AssertionError("These tests need a JDK (with the java compiler), not just a JRE");
        }
        try {
            Path directory = Files.createTempDirectory("goldie-javac");
            Path sourceDirectory = Files.createDirectories(directory.resolve("src"));
            Path classDirectory = Files.createDirectories(directory.resolve("classes"));
            List<Path> files = new ArrayList<>();
            for (Map.Entry<String, String> source : sources.entrySet()) {
                Path file = sourceDirectory.resolve(source.getKey() + ".java");
                Files.writeString(file, source.getValue(), StandardCharsets.UTF_8);
                files.add(file);
            }

            DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
            try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
                List<String> options = List.of("-d", classDirectory.toString(), "-classpath", goldieClasspath(),
                        "-encoding", "UTF-8", "-proc:none", "-Xlint:none");
                boolean ok = compiler.getTask(null, fileManager, diagnostics, options, null,
                        fileManager.getJavaFileObjectsFromPaths(files)).call();
                if (!ok) {
                    deleteRecursively(directory);
                    throw new AssertionError("Generated code does not compile:\n" + summarise(diagnostics));
                }
            }
            URLClassLoader loader = new URLClassLoader(new URL[] {classDirectory.toUri().toURL()}, TestJavac.class.getClassLoader());
            return new TestJavac(directory, loader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static TestJavac compile(String className, String source) {
        return compile(Map.of(className, source));
    }

    public Class<?> load(String className) {
        try {
            return loader.loadClass(className);
        } catch (ClassNotFoundException e) {
            throw new AssertionError("No class " + className, e);
        }
    }

    @Override
    public void close() {
        try {
            loader.close();
        } catch (IOException e) {
            // nothing useful to do
        }
        deleteRecursively(directory);
    }

    /** Where Goldie's classes were loaded from: what generated code needs on its compile classpath. */
    private static String goldieClasspath() {
        try {
            return Path.of(Language.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        } catch (Exception e) {
            return System.getProperty("java.class.path");
        }
    }

    private static String summarise(DiagnosticCollector<JavaFileObject> diagnostics) {
        return diagnostics.getDiagnostics().stream()
                .filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .limit(15)
                .map(d -> "  %s:%d: %s".formatted(d.getSource() == null ? "?" : d.getSource().getName().replaceAll(".*/", ""),
                        d.getLineNumber(), d.getMessage(null)))
                .collect(Collectors.joining("\n"));
    }

    private static void deleteRecursively(Path directory) {
        try (Stream<Path> walk = Files.walk(directory)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            // temp files; leave them
        }
    }
}
