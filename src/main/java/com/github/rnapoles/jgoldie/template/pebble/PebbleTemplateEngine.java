package com.github.rnapoles.jgoldie.template.pebble;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.GenerationOptions;
import com.github.rnapoles.jgoldie.template.Template;
import com.github.rnapoles.jgoldie.template.TemplateEngineInterface;
import com.github.rnapoles.jgoldie.template.pgt.IdentifierSettings;
import io.pebbletemplates.pebble.PebbleEngine;
import io.pebbletemplates.pebble.error.PebbleException;
import io.pebbletemplates.pebble.loader.StringLoader;
import io.pebbletemplates.pebble.template.PebbleTemplate;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.Objects;
import java.util.regex.Matcher;

/**
 * Generates source code by rendering a Pebble template with the tables of a compiled {@link Language}.
 * The variables a template sees are described in {@link PebbleModel}; {@link GoldieExtension} adds the case
 * filters and helper functions. HTML auto-escaping is switched off, because the output is code.
 * Instances are immutable and thread-safe.
 *
 * <pre>{@code
 * PebbleTemplateSource template = PebbleTemplateSource.load(Path.of("constants.peb"));
 * String code = new PebbleTemplateEngine().generate(template, language);
 * }</pre>
 *
 * Example template:
 * <pre>
 * {% for symbol in symbols %}
 * public static final int {{ symbol.name | KebabUpperCase }} = {{ symbol.index }};
 * {% endfor %}
 * </pre>
 */
public final class PebbleTemplateEngine implements TemplateEngineInterface {
    private final PebbleOptions options;

    public PebbleTemplateEngine() {
        this(PebbleOptions.defaults());
    }

    public PebbleTemplateEngine(PebbleOptions options) {
        this.options = Objects.requireNonNull(options, "options");
    }

    @Override public String name() { return "Pebble"; }

    @Override public Set<String> fileExtensions() { return Set.of("peb", "pebble"); }

    @Override public Template load(Path file) { return PebbleTemplateSource.load(file); }

    /** The options of this engine instance are replaced by {@code options}. */
    @Override
    public String generate(Template template, Language language, Path outputFile, GenerationOptions options) {
        if (!(template instanceof PebbleTemplateSource source)) {
            throw new IllegalArgumentException("Not a Pebble template: " + template);
        }
        PebbleOptions pebbleOptions = PebbleOptions.defaults()
                .withLineSeparator(options.lineSeparator())
                .withCharset(options.charset())
                .withIdentifiers(options.identifiers().applyTo(IdentifierSettings.defaults()))
                .withStrictVariables(options.strictVariables());
        return new PebbleTemplateEngine(pebbleOptions).generate(source, language, outputFile);
    }

    /** Renders the template. The {@code output} variables are empty. */
    public String generate(PebbleTemplateSource template, Language language) {
        return generate(template, language, null);
    }

    /**
     * Renders the template as if it were being saved as {@code outputFile}, which only determines the values of the
     * {@code output} variables. Nothing is written.
     *
     * @throws PebbleGenerationException if the template does not compile or fails while rendering
     */
    public String generate(PebbleTemplateSource template, Language language, Path outputFile) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(language, "language");

        Map<String, Object> model = PebbleModel.build(language, outputFile, options.identifiers());
        PebbleEngine engine = new PebbleEngine.Builder()
                .loader(new StringLoader())
                .extension(new GoldieExtension(language))
                .autoEscaping(false)
                .strictVariables(options.strictVariables())
                .build();
        try {
            PebbleTemplate compiled = engine.getTemplate(template.text());
            StringWriter writer = new StringWriter();
            compiled.evaluate(writer, model);
            return withLineSeparator(writer.toString());
        } catch (PebbleException e) {
            throw new PebbleGenerationException("Pebble template '%s': %s".formatted(template.name(), e.getMessage()), e);
        } catch (IOException | RuntimeException e) {
            throw new PebbleGenerationException("Pebble template '%s': %s".formatted(template.name(), e), e);
        }
    }

    /**
     * Renders the template and writes the result to {@code outputFile} (creating missing folders).
     *
     * @return {@code outputFile}
     */
    public Path generateToFile(PebbleTemplateSource template, Language language, Path outputFile) {
        String code = generate(template, language, outputFile);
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

    private String withLineSeparator(String text) {
        return text.replaceAll("\r\n|\r|\n", Matcher.quoteReplacement(options.lineSeparator()));
    }
}
