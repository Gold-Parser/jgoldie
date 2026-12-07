package com.github.rnapoles.jgoldie.template.pgt;

import com.github.rnapoles.jgoldie.model.Language;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Supplies the variables of one kind of block from the grammar (Strategy): one {@link Row} per repetition.
 * Non-loop blocks ({@code ##PARAMETERS}, the {@code -TABLE} wrappers) yield exactly one row.
 */
interface BlockBinding {

    /** One repetition of a block: the grammar item it stands for and the variables it defines. */
    record Row(Object entity, Map<String, Supplier<String>> variables) {}

    /** What a binding needs to know about the expansion in progress ({@code identifiers} is computed on first use). */
    record Context(Language language, RenderSettings settings, Supplier<Identifiers> identifiers, Path outputFile,
                   VariableScope parent) {}

    List<Row> rows(Context context);

    /** Variables describing the whole table ({@code %Count%}...), also visible to loop blocks without a wrapper. */
    default Map<String, Supplier<String>> tableVariables(Context context) {
        return Map.of();
    }
}
