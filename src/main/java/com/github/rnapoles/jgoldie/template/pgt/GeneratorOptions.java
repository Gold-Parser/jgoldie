package com.github.rnapoles.jgoldie.template.pgt;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Output settings for {@link PgtTemplateEngine}.
 *
 * @param lineSeparator what ends each generated line (templates may mix {@code LF} and {@code CRLF}; the output is uniform)
 * @param charset       the encoding used when a generated file is written
 */
public record GeneratorOptions(String lineSeparator, Charset charset) {

    public GeneratorOptions {
        Objects.requireNonNull(lineSeparator, "lineSeparator");
        Objects.requireNonNull(charset, "charset");
    }

    /** The platform's line separator and UTF-8. */
    public static GeneratorOptions defaults() {
        return new GeneratorOptions(System.lineSeparator(), StandardCharsets.UTF_8);
    }

    public GeneratorOptions withLineSeparator(String separator) {
        return new GeneratorOptions(separator, charset);
    }

    public GeneratorOptions withCharset(Charset newCharset) {
        return new GeneratorOptions(lineSeparator, newCharset);
    }
}
