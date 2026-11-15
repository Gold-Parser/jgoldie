package com.semitwist.goldie.cgt;

import com.semitwist.goldie.LanguageLoader;
import com.semitwist.goldie.exception.GoldieException;
import com.semitwist.goldie.exception.LanguageLoadException;
import com.semitwist.goldie.exception.LanguageNotFoundException;
import com.semitwist.goldie.model.Language;
import com.semitwist.goldie.model.LanguageValidator;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;

/** Loads languages from GOLD Parser Builder ".cgt" (Compiled Grammar Table) files. */
public final class CgtLanguageLoader implements LanguageLoader {

    @Override
    public Language load(Path file) {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file);
        } catch (NoSuchFileException e) {
            throw new LanguageNotFoundException(file.toString(), e);
        } catch (IOException e) {
            throw new LanguageLoadException("Cannot read file: " + e.getMessage(), file.toString(), e);
        }
        return load(bytes, file.toString());
    }

    public Language load(InputStream in, String filename) {
        try {
            return load(in.readAllBytes(), filename);
        } catch (IOException e) {
            throw new LanguageLoadException("Cannot read stream: " + e.getMessage(), filename, e);
        }
    }

    public Language load(byte[] bytes, String filename) {
        try {
            Language language = new LanguageAssembler().assemble(CgtReader.readAll(bytes), filename);
            List<String> problems = LanguageValidator.validate(language);
            if (!problems.isEmpty()) {
                throw new LanguageLoadException(String.join("; ", problems));
            }
            return language;
        } catch (GoldieException e) {
            throw new LanguageLoadException("Problem loading GOLD .cgt file: " + e.getMessage(), filename, e);
        }
    }
}
