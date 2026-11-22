package com.github.rnapoles.jgoldie.tools;

import java.nio.file.Path;

/** Finds compiled languages by name for the tools, e.g. {@code lang/calc.cgt} for a {@code .calc} file. */
final class LanguageLocator {
    static final String LANG_DIR_PROPERTY = "goldie.lang.dir";

    private LanguageLocator() {}

    /** The directory searched when no language file is given: {@code -Dgoldie.lang.dir}, else {@code ./lang}. */
    static Path defaultLangDir() {
        return Path.of(System.getProperty(LANG_DIR_PROPERTY, "lang"));
    }

    /** The language file for a source file, inferred from its extension. */
    static Path inferFor(Path sourceFile, Path langDir) {
        String name = sourceFile.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String extension = dot >= 0 ? name.substring(dot + 1) : "";
        return langDir.resolve(extension + ".cgt");
    }

    /** The grammar file for a source file, inferred from its extension. */
    static Path inferGrammarFor(Path sourceFile, Path langDir) {
        String cgt = inferFor(sourceFile, langDir).getFileName().toString();
        return langDir.resolve(cgt.substring(0, cgt.length() - 4) + ".grm");
    }
}
