package com.github.rnapoles.jgoldie.template;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Output settings common to every template engine.
 *
 * @param lineSeparator what ends each generated line, whatever the template used
 * @param charset       the encoding used when a generated file is written
 * @param identifiers   identifier settings that win over the template's own, so they apply on the fly
 * @param strictVariables if true a template that mentions an unknown variable fails instead of producing nothing;
 *                      only engines with named variables (Pebble) have such a thing
 */
public record GenerationOptions(String lineSeparator, Charset charset, IdentifierOverrides identifiers,
                                boolean strictVariables) {

    public GenerationOptions {
        Objects.requireNonNull(lineSeparator, "lineSeparator");
        Objects.requireNonNull(charset, "charset");
        Objects.requireNonNull(identifiers, "identifiers");
    }

    /** Platform line separator, UTF-8, no identifier overrides, strict variables. */
    public static GenerationOptions defaults() {
        return new GenerationOptions(System.lineSeparator(), StandardCharsets.UTF_8, IdentifierOverrides.none(), true);
    }

    public GenerationOptions withLineSeparator(String separator) {
        return new GenerationOptions(separator, charset, identifiers, strictVariables);
    }

    public GenerationOptions withCharset(Charset newCharset) {
        return new GenerationOptions(lineSeparator, newCharset, identifiers, strictVariables);
    }

    public GenerationOptions withIdentifiers(IdentifierOverrides overrides) {
        return new GenerationOptions(lineSeparator, charset, overrides, strictVariables);
    }

    public GenerationOptions withStrictVariables(boolean strict) {
        return new GenerationOptions(lineSeparator, charset, identifiers, strict);
    }
}
