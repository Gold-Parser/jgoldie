package com.github.rnapoles.jgoldie.template;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.model.Language;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * A template engine: reads templates of one format and renders them with the tables of a compiled
 * {@link Language}. Implementations are stateless and thread-safe; engines are looked up by file extension in a
 * {@link TemplateEngineRegistry}.
 */
public interface TemplateEngineInterface {

    /** A short name for messages, e.g. {@code Pebble}. */
    String name();

    /** The template file extensions this engine handles, lower case and without the dot, e.g. {@code peb}. */
    Set<String> fileExtensions();

    /**
     * Reads and parses a template file.
     *
     * @throws GoldieException if the file cannot be read or is malformed
     */
    Template load(Path file);

    /**
     * Renders the template as if it were being saved as {@code outputFile}, which only determines the values of
     * the template's output-file variables. Nothing is written.
     *
     * @param template a template returned by this engine's {@link #load}
     * @param outputFile may be null, in which case those variables are empty
     * @throws IllegalArgumentException if {@code template} was not loaded by this engine
     * @throws GoldieException          if rendering fails
     */
    String generate(Template template, Language language, Path outputFile, GenerationOptions options);

    /**
     * Renders the template and writes the result to {@code outputFile}, creating missing folders.
     *
     * @return {@code outputFile}
     */
    default Path generateToFile(Template template, Language language, Path outputFile, GenerationOptions options) {
        String code = generate(template, language, outputFile, options);
        try {
            Path folder = outputFile.getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.write(outputFile, code.getBytes(options.charset()));
        } catch (IOException e) {
            throw new GoldieException("Cannot write '%s': %s".formatted(outputFile, e.getMessage()), e);
        }
        return outputFile;
    }
}
