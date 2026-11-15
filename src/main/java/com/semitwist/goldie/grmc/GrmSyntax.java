package com.semitwist.goldie.grmc;

import com.semitwist.goldie.GoldEngine;
import com.semitwist.goldie.cgt.CgtLanguageLoader;
import com.semitwist.goldie.exception.LanguageLoadException;
import com.semitwist.goldie.model.Language;
import java.io.IOException;
import java.io.InputStream;

/** The GOLD meta-language itself ({@code grm.cgt}, bundled with the library), used to parse grammar files. */
final class GrmSyntax {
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

    static GoldEngine engine() {
        return Holder.ENGINE;
    }
}
