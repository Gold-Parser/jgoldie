package com.github.rnapoles.jgoldie.template.pgt;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The variables visible at one point of the expansion. Scopes nest: a block's repetition sees its own
 * variables first and then those of the blocks around it, so {@code %Index%} inside {@code ##DFA-EDGES}
 * is the index of the enclosing state. Values are computed only when a template actually uses them.
 */
final class VariableScope {
    private final VariableScope parent;
    private final Object entity;
    private final Map<String, Supplier<String>> variables;

    /**
     * @param entity    the grammar item this scope stands for (a rule, a DFA state...), found by nested blocks
     * @param variables lower-case variable name to value
     */
    VariableScope(VariableScope parent, Object entity, Map<String, Supplier<String>> variables) {
        this.parent = parent;
        this.entity = entity;
        this.variables = variables;
    }

    static VariableScope root() {
        return new VariableScope(null, null, Map.of());
    }

    Optional<String> lookup(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        for (VariableScope scope = this; scope != null; scope = scope.parent) {
            Supplier<String> supplier = scope.variables.get(key);
            if (supplier != null) {
                return Optional.of(supplier.get());
            }
        }
        return Optional.empty();
    }

    /** The innermost enclosing entity of the given type. */
    <T> Optional<T> nearest(Class<T> type) {
        for (VariableScope scope = this; scope != null; scope = scope.parent) {
            if (type.isInstance(scope.entity)) {
                return Optional.of(type.cast(scope.entity));
            }
        }
        return Optional.empty();
    }
}
