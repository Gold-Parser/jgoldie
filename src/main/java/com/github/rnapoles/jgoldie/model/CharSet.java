package com.github.rnapoles.jgoldie.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * An immutable set of Unicode code points, stored as sorted, non-overlapping,
 * non-adjacent ranges so that membership tests are a binary search.
 */
public final class CharSet {

    /** An inclusive range of code points. */
    public record Range(int start, int end) {
        public Range {
            if (start < 0 || end > Character.MAX_CODE_POINT || start > end) {
                throw new IllegalArgumentException("Invalid code point range: " + start + ".." + end);
            }
        }
    }

    public static final CharSet EMPTY = new CharSet(new int[0]);

    /** Flattened {@code [start0, end0, start1, end1, ...]}. */
    private final int[] bounds;

    private CharSet(int[] bounds) {
        this.bounds = bounds;
    }

    /** Builds a set containing every code point of {@code chars}. */
    public static CharSet of(String chars) {
        return ofCodePoints(chars.codePoints().toArray());
    }

    public static CharSet ofCodePoints(int... codePoints) {
        int[] sorted = Arrays.stream(codePoints).distinct().sorted().toArray();
        List<Range> ranges = new ArrayList<>();
        int i = 0;
        while (i < sorted.length) {
            int start = sorted[i];
            int end = start;
            while (i + 1 < sorted.length && sorted[i + 1] == end + 1) {
                end = sorted[++i];
            }
            ranges.add(new Range(start, end));
            i++;
        }
        return ofRanges(ranges);
    }

    /** Builds a set from arbitrary (possibly overlapping or unsorted) ranges. */
    public static CharSet ofRanges(Collection<Range> ranges) {
        List<Range> sorted = new ArrayList<>(ranges);
        sorted.sort(Comparator.comparingInt(Range::start));
        List<int[]> merged = new ArrayList<>();
        for (Range range : sorted) {
            int[] last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last != null && range.start() <= last[1] + 1) {
                last[1] = Math.max(last[1], range.end());
            } else {
                merged.add(new int[] {range.start(), range.end()});
            }
        }
        int[] flat = new int[merged.size() * 2];
        for (int i = 0; i < merged.size(); i++) {
            flat[2 * i] = merged.get(i)[0];
            flat[2 * i + 1] = merged.get(i)[1];
        }
        return new CharSet(flat);
    }

    public boolean matches(int codePoint) {
        int low = 0;
        int high = bounds.length / 2 - 1;
        while (low <= high) {
            int mid = (low + high) >>> 1;
            if (codePoint < bounds[2 * mid]) {
                high = mid - 1;
            } else if (codePoint > bounds[2 * mid + 1]) {
                low = mid + 1;
            } else {
                return true;
            }
        }
        return false;
    }

    public boolean isEmpty() {
        return bounds.length == 0;
    }

    public List<Range> ranges() {
        List<Range> ranges = new ArrayList<>(bounds.length / 2);
        for (int i = 0; i < bounds.length; i += 2) {
            ranges.add(new Range(bounds[i], bounds[i + 1]));
        }
        return List.copyOf(ranges);
    }

    /** Expands every range into the individual characters, in ascending order. */
    public String toRawChars() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < bounds.length; i += 2) {
            for (int cp = bounds[i]; cp <= bounds[i + 1]; cp++) {
                sb.appendCodePoint(cp);
            }
        }
        return sb.toString();
    }

    /** The set containing every code point from {@code first} to {@code last}, inclusive. */
    public static CharSet ofRange(int first, int last) {
        return ofRanges(List.of(new Range(first, last)));
    }

    /** The number of code points in the set. */
    public int size() {
        long total = 0;
        for (int i = 0; i < bounds.length; i += 2) {
            total += (long) bounds[i + 1] - bounds[i] + 1;
        }
        return (int) Math.min(total, Integer.MAX_VALUE);
    }

    /** Every code point in the set, in ascending order. */
    public int[] toCodePoints() {
        int[] result = new int[size()];
        int n = 0;
        for (int i = 0; i < bounds.length; i += 2) {
            for (int cp = bounds[i]; cp <= bounds[i + 1]; cp++) {
                result[n++] = cp;
            }
        }
        return result;
    }

    /** The code points of this set that are not in {@code other}. */
    public CharSet minus(CharSet other) {
        List<Range> result = new ArrayList<>();
        List<Range> removals = other.ranges();
        for (Range range : ranges()) {
            int start = range.start();
            for (Range cut : removals) {
                if (cut.end() < start || cut.start() > range.end()) {
                    continue;
                }
                if (cut.start() > start) {
                    result.add(new Range(start, cut.start() - 1));
                }
                start = cut.end() + 1;
                if (start > range.end()) {
                    break;
                }
            }
            if (start <= range.end()) {
                result.add(new Range(start, range.end()));
            }
        }
        return ofRanges(result);
    }

    public CharSet union(CharSet other) {
        List<Range> all = new ArrayList<>(ranges());
        all.addAll(other.ranges());
        return ofRanges(all);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CharSet other && Arrays.equals(bounds, other.bounds);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(bounds);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("CharSet[");
        for (int i = 0; i < bounds.length; i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(String.format("U+%04X..U+%04X", bounds[i], bounds[i + 1]));
        }
        return sb.append(']').toString();
    }
}
