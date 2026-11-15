package com.semitwist.goldie.grmc.ast;

import java.util.ArrayList;
import java.util.Comparator;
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

    /** Entries ordered by case-insensitive name. */
    public List<Entry<V>> sortedEntries() {
        List<Entry<V>> sorted = entries();
        sorted.sort(Comparator.comparing(e -> key(e.name())));
        return sorted;
    }

    public List<V> values() {
        return entries.values().stream().map(Entry::value).toList();
    }
}
