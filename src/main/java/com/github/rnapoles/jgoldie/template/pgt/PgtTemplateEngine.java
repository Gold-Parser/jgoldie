package com.github.rnapoles.jgoldie.template.pgt;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.GenerationOptions;
import com.github.rnapoles.jgoldie.template.IdentifierOverrides;
import com.github.rnapoles.jgoldie.template.Template;
import com.github.rnapoles.jgoldie.template.TemplateEngineInterface;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Set;

/**
 * Generates source code (a "skeleton program") by expanding a {@link ProgramTemplate} with the tables of a
 * compiled {@link Language}: constants for every symbol and rule, case statements, or the complete parse tables.
 * Instances are immutable and thread-safe.
 *
 * <pre>{@code
 * Language language = new CgtLanguageLoader().load(Path.of("calc.cgt"));
 * ProgramTemplate template = ProgramTemplate.load(Path.of("templates/C-Sharp_-_Calitha.pgt"));
 * new PgtCodeGenerator().generateToFile(template, language, Path.of("Calc." + template.header().fileExtension()));
 * }</pre>
 */
public final class PgtTemplateEngine implements TemplateEngineInterface {
    private final GeneratorOptions options;

    public PgtTemplateEngine() {
        this(GeneratorOptions.defaults());
    }

    public PgtTemplateEngine(GeneratorOptions options) {
        this.options = Objects.requireNonNull(options, "options");
    }

    @Override public String name() { return "GOLD program template"; }

    @Override public Set<String> fileExtensions() { return Set.of("pgt"); }

    @Override public Template load(Path file) { return ProgramTemplate.load(file); }

    /** The identifier settings in {@code options} override those of the template's tags, wherever they appear. */
    @Override
    public String generate(Template template, Language language, Path outputFile, GenerationOptions options) {
        if (!(template instanceof ProgramTemplate program)) {
            throw new IllegalArgumentException("Not a GOLD program template: " + template);
        }
        Objects.requireNonNull(language, "language");
        return new TemplateRenderer(language, options.lineSeparator(), outputFile, options.identifiers())
                .render(program);
    }

    /** Expands the template. The output-file variables ({@code %OutputFile%}...) are empty. */
    public String generate(ProgramTemplate template, Language language) {
        return generate(template, language, null);
    }

    /**
     * Expands the template as if it were being saved as {@code outputFile}, which only determines the values of
     * {@code %OutputFile%}, {@code %OutputFileBase%}, {@code %OutputFilePath%} and {@code %OutputPath%}.
     * Nothing is written.
     */
    public String generate(ProgramTemplate template, Language language, Path outputFile) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(language, "language");
        return new TemplateRenderer(language, options.lineSeparator(), outputFile).render(template);
    }

    /**
     * Expands the template and writes the result to {@code outputFile} (creating missing folders).
     *
     * @return {@code outputFile}
     * @throws GoldieException if the file cannot be written
     */
    public Path generateToFile(ProgramTemplate template, Language language, Path outputFile) {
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
}
