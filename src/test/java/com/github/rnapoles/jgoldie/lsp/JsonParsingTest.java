package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class JsonParsingTest {

    @Test
    void parsesNestedObjectsAndArrays() {
        Object value = Json.parse("{\"a\":{\"b\":[1,2.5,true,null,\"x\"]}}");
        assertEquals(java.util.Arrays.asList(1L, 2.5, true, null, "x"), Json.get(value, "a", "b"));
    }

    @Test
    void decodesEscapesIncludingUnicode() {
        assertEquals("a\"b\\c\né", Json.parse("\"a\\\"b\\\\c\\n\\u00e9\""));
    }

    @Test
    void rejectsTextAfterTheValue() {
        assertThrows(Json.JsonException.class, () -> Json.parse("{} x"));
    }

    @Test
    void rejectsUnterminatedString() {
        assertThrows(Json.JsonException.class, () -> Json.parse("\"abc"));
    }
}
