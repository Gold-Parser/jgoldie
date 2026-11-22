package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.tools.tree.JsonTreeFormatter;
import com.github.rnapoles.jgoldie.tools.tree.TokenTreeConverter;
import com.github.rnapoles.jgoldie.tools.tree.TreeFormatter;
import com.github.rnapoles.jgoldie.tools.tree.TreeNode;
import com.github.rnapoles.jgoldie.tools.tree.XmlTreeFormatter;
import org.junit.jupiter.api.Test;

class TreeFormatterTest {

    private static TreeNode sample() {
        return new TreeNode("root").attribute("n", 1).attribute("s", "a\"b\n").attribute("ok", true)
                .child(new TreeNode("kid"));
    }

    @Test
    void compactJson() {
        assertEquals("{\"name\":\"root\",\"attributes\":{\"n\":1,\"s\":\"a\\\"b\\n\",\"ok\":true},"
                + "\"children\":[{\"name\":\"kid\"}]}", new JsonTreeFormatter(false).format(sample()));
    }

    @Test
    void prettyJson() {
        String expected = """
                {
                  "name": "root",
                  "attributes": {
                    "n": 1,
                    "s": "a\\"b\\n",
                    "ok": true
                  },
                  "children": [
                    {
                      "name": "kid"
                    }
                  ]
                }
                """;
        assertEquals(expected, new JsonTreeFormatter(true).format(sample()));
    }

    @Test
    void jsonEscapesControlCharacters() {
        String json = new JsonTreeFormatter(false).format(new TreeNode("a\u0001\t"));
        assertEquals("{\"name\":\"a\\u0001\\t\"}", json);
    }

    @Test
    void compactXml() {
        assertEquals("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<node name=\"root\" n=\"1\" s=\"a&quot;b&#10;\" ok=\"true\"><node name=\"kid\"/></node>",
                new XmlTreeFormatter(false).format(sample()));
    }

    @Test
    void prettyXmlIsIndented() {
        String xml = new XmlTreeFormatter(true).format(new TreeNode("<a&b>").child(new TreeNode("c")));
        assertEquals("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<node name=\"&lt;a&amp;b&gt;\">\n  <node name=\"c\"/>\n</node>\n", xml);
    }

    @Test
    void factorySelectsByType() {
        assertTrue(TreeFormatter.of("json", true) instanceof JsonTreeFormatter);
        assertTrue(TreeFormatter.of("xml", false) instanceof XmlTreeFormatter);
        assertThrows(IllegalArgumentException.class, () -> TreeFormatter.of("yaml", false));
    }

    @Test
    void convertsTokensToNodes() {
        var engine = GoldEngine.fromCgt(TestLanguages.lang("calc.cgt"));
        TreeNode node = TokenTreeConverter.convert(engine.parse("1+2").root());
        assertEquals("0: <Add Exp>", node.name());
        assertEquals(3, node.children().size());
        assertEquals("1: +", node.children().get(1).name());
        assertEquals(1, node.attributes().get("line"));
        assertEquals("NonTerminal", node.attributes().get("type"));
        // Attribute order is stable and meaningful.
        assertEquals("[srcIndexStart, srcLength, line, type, symbol, commentMode, isTerminal]",
                node.attributes().keySet().toString());
    }
}
