package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.grmc.CompilationResult;
import com.github.rnapoles.jgoldie.grmc.CompilerOptions;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.model.Language;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Locale;

/** What the code-generating commands have in common. */
final class ToolSupport {

    private ToolSupport() {}

    /** A {@code .grm} file is compiled (warnings go to {@code err}); anything else is read as a compiled {@code .cgt}. */
    static Language loadGrammar(Path file, PrintStream err) {
        return loadGrammar(file, CompilerOptions.defaults(), err);
    }

    /** As {@link #loadGrammar(Path, PrintStream)}, compiling a {@code .grm} file with the given options. */
    static Language loadGrammar(Path file, CompilerOptions compilerOptions, PrintStream err) {
        if (file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".grm")) {
            CompilationResult result = new GrammarCompiler(compilerOptions).compileFile(file);
            if (!result.diagnostics().all().isEmpty()) {
                err.println(result.diagnostics().summary());
            }
            return result.language();
        }
        return new CgtLanguageLoader().load(file);
    }

    /** The line separator named by {@code --eol} ({@code lf}, {@code crlf} or {@code platform}, the default). */
    static String lineSeparator(Options options) {
        String eol = options.get("eol", "platform").toLowerCase(Locale.ROOT);
        return switch (eol) {
            case "lf" -> "\n";
            case "crlf" -> "\r\n";
            case "platform" -> System.lineSeparator();
            default -> throw new IllegalArgumentException("--eol must be lf, crlf or platform, not '" + eol + "'");
        };
    }

    /** The encoding named by {@code --charset}, UTF-8 by default. */
    static Charset charset(Options options) {
        return options.isSet("charset") ? Charset.forName(options.get("charset", "UTF-8")) : StandardCharsets.UTF_8;
    }

    /** {@code <grammar name without extension>.<extension>}, with {@code txt} if the template names no extension. */
    static String defaultOutputName(Path grammarFile, String extension) {
        String name = grammarFile.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        return base + "." + (extension.isEmpty() ? "txt" : extension);
    }

    static int usageError(PrintStream err, String message) {
        err.println(message);
        err.println("Run with --help to see usage.");
        return 1;
    }
}
