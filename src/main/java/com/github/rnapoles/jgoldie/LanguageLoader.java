package com.github.rnapoles.jgoldie;

import com.github.rnapoles.jgoldie.exception.LanguageLoadException;
import com.github.rnapoles.jgoldie.exception.LanguageNotFoundException;
import com.github.rnapoles.jgoldie.model.Language;
import java.nio.file.Path;

/** Loads a compiled {@link Language} from some source (Strategy). */
public interface LanguageLoader {
    /**
     * @throws LanguageNotFoundException if the file does not exist
     * @throws LanguageLoadException      if it cannot be understood
     */
    Language load(Path file);
}
