package com.github.rnapoles.jgoldie.grmc.ast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A map keyed by case-insensitive names that remembers the spelling used when each name was first added
 * and iterates in insertion order (so compilation is deterministic).
 */
public final class NameTable<V> {

    /** A name (as first spelled) and its value. */
    public record Entry<V>(String name, V value) {}

    private final Map<String, Entry<V>> entries = new LinkedHashMap<>();

    static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    public boolean contains(String name) {
        return entries.containsKey(key(name));
    }

    /** @return the value, or null if the name is not present */
    public V get(String name) {
        Entry<V> entry = entries.get(key(name));
        return entry == null ? null : entry.value();
    }

    /** Adds or replaces a value; a replaced name keeps its original spelling and position. */
    public void put(String name, V value) {
        entries.merge(key(name), new Entry<>(name, value), (old, added) -> new Entry<>(old.name(), added.value()));
    }

    public void remove(String name) {
        entries.remove(key(name));
    }

    public int size() {
        return entries.size();
    }

    /** Entries in insertion order. */
    public List<Entry<V>> entries() {
        return new ArrayList<>(entries.values());
    }

    /**
     * Punctuation in the order of the culture-aware string comparison that GOLD (.NET) sorts its tables with:
     * not ASCII order, e.g. {@code -} sorts before {@code (} and {@code +} after {@code /}.
     */
    private static final String PUNCTUATION_ORDER = "_-,;:!?.'\"()[]{}@*/\\&#%`^+<=>|~$";

    /** Weight of one character: whitespace, punctuation, digits, then letters; other characters by code point. */
    private static int weight(char c) {
        if (Character.isWhitespace(c)) {
            return c;
        }
        int punctuation = PUNCTUATION_ORDER.indexOf(c);
        if (punctuation >= 0) {
            return 0x100 + punctuation;
        }
        if (c >= '0' && c <= '9') {
            return 0x200 + (c - '0');
        }
        if (c >= 'a' && c <= 'z') {
            return 0x300 + (c - 'a');
        }
        return 0x1000 + c;
    }

    static int compareNames(String left, String right) {
        String l = key(left);
        String r = key(right);
        int n = Math.min(l.length(), r.length());
        for (int i = 0; i < n; i++) {
            int d = Integer.compare(weight(l.charAt(i)), weight(r.charAt(i)));
            if (d != 0) {
                return d;
            }
        }
        return Integer.compare(l.length(), r.length());
    }

    /** Entries in GOLD's table order: case-insensitive, with GOLD's (culture-aware) ordering of punctuation. */
    public List<Entry<V>> sortedEntries() {
        List<Entry<V>> sorted = entries();
        sorted.sort((x, y) -> compareNames(x.name(), y.name()));
        return sorted;
    }

    public List<V> values() {
        return entries.values().stream().map(Entry::value).toList();
    }
}
