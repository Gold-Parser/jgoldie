package com.github.rnapoles.jgoldie.cgt;

import java.util.List;

/** One record of a CGT file: its type and the values that followed the type code. */
record CgtRecord(CgtEntryType type, List<CgtValue> values) {
    CgtRecord {
        values = List.copyOf(values);
    }

    int size() {
        return values.size();
    }

    CgtValue get(int index) {
        return values.get(index);
    }

    int intAt(int index) {
        return values.get(index).asInt();
    }
}
