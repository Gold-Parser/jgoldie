package com.github.rnapoles.jgoldie.lsp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HoverParameterTest {

    @Test
    void explainsAKnownParameter() {
        String md = HoverFixtures.markdownAt("\"Auto White|space\" = False\n");
        assertTrue(md.contains("**Parameter** `Auto Whitespace`") && md.contains("`Whitespace` terminal"), md);
    }

    @Test
    void ignoresCaseOfTheParameterName() {
        assertTrue(HoverFixtures.markdownAt("\"start sym|bol\" = <A>\n").contains("nonterminal the whole input"));
    }

    @Test
    void unknownParameterHasNoHover() {
        assertEquals(null, HoverFixtures.markdownAt("\"Bog|us\" = x\n"));
    }
}
