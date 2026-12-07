package com.github.rnapoles.jgoldie.template.pebble;

import java.util.List;

/** The result of converting a {@code .pgt} template: Pebble template text and anything worth mentioning. */
public record PebbleConversion(String text, List<String> warnings) {
    public PebbleConversion {
        warnings = List.copyOf(warnings);
    }
}
