package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class JsonWritingTest {

    @Test
    void writesObjectsInInsertionOrder() {
        assertEquals("{\"b\":1,\"a\":[true,null]}", Json.write(Json.obj("b", 1, "a", java.util.Arrays.asList(true, null))));
    }

    @Test
    void escapesQuotesBackslashesAndControlCharacters() {
        assertEquals("\"\\\"\\\\\\n\\u0001\"", Json.write("\"\\\n\u0001"));
    }

    @Test
    void roundTripsThroughTheParser() {
        Object value = Json.obj("list", List.of(1, "two"), "nested", Json.obj("k", "v"));
        assertEquals(Json.write(value), Json.write(Json.parse(Json.write(value))));
    }
}
