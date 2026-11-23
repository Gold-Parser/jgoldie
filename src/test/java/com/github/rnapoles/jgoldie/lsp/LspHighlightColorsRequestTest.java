package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class LspHighlightColorsRequestTest {

    @Test
    void reportsTheDefaultColorOfEachCategoryAndHowItIsSent() {
        LspSession s = new LspSession();
        s.initialize();
        int id = s.request("goldie/highlightColors", Json.obj());
        Object r = LspSession.responseTo(s.run(), id);
        assertEquals("#1565C0", Json.string(r, "result", "categories", "nonterminal", "color"));
        assertEquals("type", Json.string(r, "result", "categories", "nonterminal", "tokenType"));
        assertEquals(List.of("defaultLibrary"), Json.get(r, "result", "categories", "builtinSet", "tokenModifiers"));
        assertEquals(List.of("italic"), Json.get(r, "result", "categories", "comment", "style"));
    }

    @Test
    void colorsFileInitializationOptionReplacesTheColors() throws IOException {
        Path file = Files.createTempFile("colors", ".properties");
        try {
            Files.writeString(file, "nonterminal = #010203\n");
            LspSession s = new LspSession();
            s.request("initialize", Json.obj("initializationOptions", Json.obj("colorsFile", file.toString())));
            int id = s.request("goldie/highlightColors", Json.obj());
            assertEquals("#010203", Json.string(LspSession.responseTo(s.run(), id), "result", "categories", "nonterminal", "color"));
        } finally {
            Files.delete(file);
        }
    }

    @Test
    void anUnreadableColorsFileKeepsTheColorsAndIsLogged() {
        LspSession s = new LspSession();
        s.request("initialize", Json.obj("initializationOptions", Json.obj("colorsFile", "/no/such/colors.properties")));
        int id = s.request("goldie/highlightColors", Json.obj());
        var messages = s.run();
        assertEquals("#1565C0", Json.string(LspSession.responseTo(messages, id), "result", "categories", "nonterminal", "color"));
        assertTrue(s.log.contains("Cannot read colorsFile"), s.log);
    }

    @Test
    void warningsOfTheColorsFileAreLogged() throws IOException {
        Path file = Files.createTempFile("colors", ".properties");
        try {
            Files.writeString(file, "set = blue\n");
            LspSession s = new LspSession();
            s.request("initialize", Json.obj("initializationOptions", Json.obj("colorsFile", file.toString())));
            s.run();
            assertTrue(s.log.contains("Bad colour 'blue'"), s.log);
        } finally {
            Files.delete(file);
        }
    }
}
