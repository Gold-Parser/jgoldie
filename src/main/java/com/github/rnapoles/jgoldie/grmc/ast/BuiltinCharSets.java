package com.github.rnapoles.jgoldie.grmc.ast;

import com.github.rnapoles.jgoldie.model.CharSet;

/** The character sets every GOLD grammar can use without defining them, such as {@code {Letter}}. */
public final class BuiltinCharSets {
    private static final int NBSP = 0x00A0;

    private BuiltinCharSets() {}

    /** A fresh, modifiable table (a grammar adds its own sets to it). */
    public static NameTable<CharSet> createTable() {
        NameTable<CharSet> t = new NameTable<>();

        t.put("HT", CharSet.of("\t"));
        t.put("LF", CharSet.of("\n"));
        t.put("VT", CharSet.of("\u000B"));
        t.put("FF", CharSet.of("\f"));
        t.put("CR", CharSet.of("\r"));
        t.put("Space", CharSet.of(" "));
        t.put("NBSP", CharSet.ofCodePoints(NBSP));
        t.put("Euro Sign", CharSet.of("\u20AC"));

        t.put("Number", CharSet.ofRange('0', '9'));
        t.put("Digit", t.get("Number"));
        t.put("Letter", CharSet.ofRange('a', 'z').union(CharSet.ofRange('A', 'Z')));
        t.put("AlphaNumeric", t.get("Number").union(t.get("Letter")));

        // GOLD's {Printable} ends at 0x7E: 0x7F (DEL) is a control character. (The original D compiler went to 0x7F.)
        t.put("Printable", CharSet.ofRange(0x20, 0x7E).union(CharSet.ofCodePoints(NBSP)));
        t.put("Whitespace", CharSet.of(" \t\n\u000B\f\r").union(CharSet.ofCodePoints(NBSP)));
        t.put("All Whitespace", t.get("Whitespace")
                .union(CharSet.of("\u0085\u1680\u180E\u2028\u2029\u202F\u205F\u3000"))
                .union(CharSet.ofRange(0x2000, 0x200A)));

        t.put("ANSI Mapped", CharSet.ofRange(0x80, 0x9F));
        t.put("Control Codes", CharSet.ofRange(0x01, 0x1F).union(t.get("ANSI Mapped")));
        t.put("Printable Extended", CharSet.ofRange(0x81, 0xFF));
        t.put("ANSI Printable", t.get("Printable").union(t.get("ANSI Mapped")).union(t.get("Printable Extended")));
        t.put("Letter Extended", CharSet.ofRange(0xC0, 0xFF).minus(CharSet.ofCodePoints(0xD7, 0xF7)));

        // Exactly as the original compiler defines it (including the 0xDC00-0xDFFF range).
        t.put("All Valid", CharSet.ofRange(0x0001, 0xD7FF).union(CharSet.ofRange(0xDC00, 0xFFEF)));

        range(t, "Latin Extended", 0x0100, 0x02AF);
        range(t, "Greek", 0x0370, 0x03FF);
        range(t, "Cyrillic", 0x0400, 0x04FF);
        range(t, "Cyrillic Supplementary", 0x0500, 0x052F);
        range(t, "Armenian", 0x0530, 0x058F);
        range(t, "Hebrew", 0x0590, 0x05FF);
        range(t, "Arabic", 0x0600, 0x06FF);
        range(t, "Syriac", 0x0700, 0x074F);
        range(t, "Thaana", 0x0780, 0x07BF);
        range(t, "Devanagari", 0x0900, 0x097F);
        range(t, "Bengali", 0x0980, 0x09FF);
        range(t, "Gurmukhi", 0x0A00, 0x0A7F);
        range(t, "Gujarati", 0x0A80, 0x0AFF);
        range(t, "Oriya", 0x0B00, 0x0B7F);
        range(t, "Tamil", 0x0B80, 0x0BFF);
        range(t, "Telugu", 0x0C00, 0x0C7F);
        range(t, "Kannada", 0x0C80, 0x0CFF);
        range(t, "Malayalam", 0x0D00, 0x0D7F);
        range(t, "Sinhala", 0x0D80, 0x0DFF);
        range(t, "Thai", 0x0E00, 0x0E7F);
        range(t, "Lao", 0x0E80, 0x0EFF);
        range(t, "Tibetan", 0x0F00, 0x0FFF);
        range(t, "Myanmar", 0x1000, 0x109F);
        range(t, "Georgian", 0x10A0, 0x10FF);
        range(t, "Hangul Jamo", 0x1100, 0x11FF);
        range(t, "Ethiopic", 0x1200, 0x137F);
        range(t, "Cherokee", 0x13A0, 0x13FF);
        range(t, "Ogham", 0x1680, 0x169F);
        range(t, "Runic", 0x16A0, 0x16FF);
        range(t, "Tagalog", 0x1700, 0x171F);
        range(t, "Hanunoo", 0x1720, 0x173F);
        range(t, "Buhid", 0x1740, 0x175F);
        range(t, "Tagbanwa", 0x1760, 0x177F);
        range(t, "Khmer", 0x1780, 0x17FF);
        range(t, "Mongolian", 0x1800, 0x18AF);
        range(t, "Latin Extended Additional", 0x1E00, 0x1EFF);
        range(t, "Greek Extended", 0x1F00, 0x1FFF);
        range(t, "Hiragana", 0x3040, 0x309F);
        range(t, "Katakana", 0x30A0, 0x30FF);
        range(t, "Bopomofo", 0x3100, 0x312F);
        range(t, "Kanbun", 0x3190, 0x319F);
        range(t, "Bopomofo Extended", 0x31A0, 0x31BF);
        return t;
    }

    private static void range(NameTable<CharSet> table, String name, int first, int last) {
        table.put(name, CharSet.ofRange(first, last));
    }
}
