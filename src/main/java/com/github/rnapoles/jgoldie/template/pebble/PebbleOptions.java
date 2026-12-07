package com.github.rnapoles.jgoldie.template.pebble;

import com.github.rnapoles.jgoldie.template.pgt.IdentifierSettings;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Settings for {@link PebbleTemplateEngine}.
 *
 * @param lineSeparator   every line ending of the generated text (whatever the template used) is replaced by this
 * @param charset         the encoding used when a generated file is written
 * @param identifiers     how the {@code id} of each symbol and rule in the model is generated
 * @param strictVariables if true (the default) a template that mentions an unknown variable fails instead of
 *                        silently producing nothing, which catches typos
 */
public record PebbleOptions(String lineSeparator, Charset charset, IdentifierSettings identifiers, boolean strictVariables) {

    public PebbleOptions {
        Objects.requireNonNull(lineSeparator, "lineSeparator");
        Objects.requireNonNull(charset, "charset");
        Objects.requireNonNull(identifiers, "identifiers");
    }

    /** Platform line separator, UTF-8, default identifier settings, strict variables. */
    public static PebbleOptions defaults() {
        return new PebbleOptions(System.lineSeparator(), StandardCharsets.UTF_8, IdentifierSettings.defaults(), true);
    }

    public PebbleOptions withLineSeparator(String separator) {
        return new PebbleOptions(separator, charset, identifiers, strictVariables);
    }

    public PebbleOptions withCharset(Charset newCharset) {
        return new PebbleOptions(lineSeparator, newCharset, identifiers, strictVariables);
    }

    public PebbleOptions withIdentifiers(IdentifierSettings settings) {
        return new PebbleOptions(lineSeparator, charset, settings, strictVariables);
    }

    public PebbleOptions withStrictVariables(boolean strict) {
        return new PebbleOptions(lineSeparator, charset, identifiers, strict);
    }
}
