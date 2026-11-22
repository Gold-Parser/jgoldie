package com.github.rnapoles.jgoldie.diagnostic;

import java.util.List;

/** Writes the list of things the parser expected, optionally shortened. */
final class ExpectedList {

    private ExpectedList() {}

    /** @param limit the most entries to list; 0 or less means all */
    static String join(List<String> expected, int limit) {
        if (limit <= 0 || expected.size() <= limit) {
            return String.join(", ", expected);
        }
        return String.join(", ", expected.subList(0, limit)) + ", ... (" + (expected.size() - limit) + " more)";
    }
}
