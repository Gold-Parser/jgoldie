package com.semitwist.goldie;

import com.semitwist.goldie.model.Language;
import java.nio.file.Path;

/** Loads a compiled {@link Language} from some source (Strategy). */
public interface LanguageLoader {
    /**
     * @throws com.semitwist.goldie.exception.LanguageNotFoundException if the file does not exist
     * @throws com.semitwist.goldie.exception.LanguageLoadException      if it cannot be understood
     */
    Language load(Path file);
}
