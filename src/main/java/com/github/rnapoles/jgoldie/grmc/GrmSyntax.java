package com.github.rnapoles.jgoldie.grmc;

import com.github.rnapoles.jgoldie.GoldEngine;
import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.exception.LanguageLoadException;
import com.github.rnapoles.jgoldie.model.Language;
import java.io.IOException;
import java.io.InputStream;

/** The GOLD meta-language itself ({@code grm.cgt}, bundled with the library), used to parse grammar files. */
public final class GrmSyntax {
    private static final String RESOURCE = "grm.cgt";

    private GrmSyntax() {}

    /** Lazily loaded, shared and immutable. */
    private static final class Holder {
        static final GoldEngine ENGINE = load();

        private static GoldEngine load() {
            try (InputStream in = GrmSyntax.class.getResourceAsStream(RESOURCE)) {
                if (in == null) {
                    throw new LanguageLoadException("Bundled resource '" + RESOURCE + "' is missing");
                }
                Language language = new CgtLanguageLoader().load(in, "(bundled) " + RESOURCE);
                return GoldEngine.of(language);
            } catch (IOException e) {
                throw new LanguageLoadException("Cannot read bundled " + RESOURCE + ": " + e.getMessage());
            }
        }
    }

    public static GoldEngine engine() {
        return Holder.ENGINE;
    }
}
