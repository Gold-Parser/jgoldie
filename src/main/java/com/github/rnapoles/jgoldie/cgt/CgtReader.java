package com.github.rnapoles.jgoldie.cgt;

import com.github.rnapoles.jgoldie.exception.LanguageLoadException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

/** Decodes the binary structure of a GOLD "Compiled Grammar Table" v1.0 file into records. */
final class CgtReader {
    static final String FILE_HEADER = "GOLD Parser Tables/v1.0";

    private final ByteBuffer in;

    private CgtReader(byte[] bytes) {
        this.in = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
    }

    static List<CgtRecord> readAll(byte[] bytes) {
        try {
            return new CgtReader(bytes).readFile();
        } catch (BufferUnderflowException e) {
            throw new LanguageLoadException("Unexpected end of file");
        }
    }

    /** What could be read from a file, and why reading stopped if it did not reach the end. */
    record Partial(String header, List<CgtRecord> records, String error) {
        boolean complete() {
            return error == null;
        }
    }

    /** Reads as much of the file as is valid; never throws for malformed content. */
    static Partial readLenient(byte[] bytes) {
        CgtReader reader = new CgtReader(bytes);
        List<CgtRecord> records = new ArrayList<>();
        String header = "";
        try {
            header = reader.readString();
            if (!FILE_HEADER.equals(header)) {
                return new Partial(header, records, "Unexpected filetype field: expected \"%s\" but found \"%s\""
                        .formatted(FILE_HEADER, header));
            }
            while (reader.in.hasRemaining()) {
                records.add(reader.readRecord());
            }
            return new Partial(header, records, null);
        } catch (BufferUnderflowException e) {
            return new Partial(header, records, "Unexpected end of file after record #" + records.size());
        } catch (RuntimeException e) {
            return new Partial(header, records, "Record #" + records.size() + ": " + e.getMessage());
        }
    }

    private List<CgtRecord> readFile() {
        String header = readString();
        if (!FILE_HEADER.equals(header)) {
            throw new LanguageLoadException(
                    "Unexpected filetype field%nExpected: \"%s\"%nFound:    \"%s\"".formatted(FILE_HEADER, header));
        }
        List<CgtRecord> records = new ArrayList<>();
        while (in.hasRemaining()) {
            records.add(readRecord());
        }
        return records;
    }

    private CgtRecord readRecord() {
        int recordCode = in.get() & 0xFF;
        if (recordCode != 'M') {
            throw new LanguageLoadException(
                    "Expected record type 'M' (Multitype) but found #%d '%c'".formatted(recordCode, (char) recordCode));
        }
        int valueCount = in.getShort() - 1; // the entry-type byte is not counted
        int typeCode = readValue(CgtDataType.BYTE).asByte();
        CgtEntryType type = CgtEntryType.fromCode(typeCode);

        if (valueCount < type.fixedFormat().size()) {
            throw new LanguageLoadException("%s record has %d values, expected at least %d"
                    .formatted(type.displayName(), valueCount, type.fixedFormat().size()));
        }
        List<CgtValue> values = new ArrayList<>(valueCount);
        for (CgtDataType expected : type.fixedFormat()) {
            values.add(readValue(expected));
        }
        while (values.size() < valueCount) {
            values.add(readValue(null));
        }
        return new CgtRecord(type, values);
    }

    /** Reads one value; if {@code expected} is non-null the stored type must match. */
    private CgtValue readValue(CgtDataType expected) {
        CgtDataType actual = CgtDataType.fromCode(in.get() & 0xFF);
        if (expected != null && actual != expected) {
            throw new LanguageLoadException("Expected type %s ('%c') but got %s ('%c')"
                    .formatted(expected, expected.code(), actual, actual.code()));
        }
        return switch (actual) {
            case EMPTY -> new CgtValue.Empty();
            case BYTE -> new CgtValue.Byte(in.get() & 0xFF);
            case BOOLEAN -> new CgtValue.Bool(readBoolean());
            case INTEGER -> new CgtValue.Int(in.getShort());
            case STRING -> new CgtValue.Str(readString());
        };
    }

    private boolean readBoolean() {
        int raw = in.get() & 0xFF;
        if (raw > 1) {
            throw new LanguageLoadException("Expected a Boolean (0 or 1) but got %d".formatted(raw));
        }
        return raw == 1;
    }

    /** A null-terminated UTF-16LE string. */
    private String readString() {
        StringBuilder sb = new StringBuilder();
        for (char c = in.getChar(); c != 0; c = in.getChar()) {
            sb.append(c);
        }
        return sb.toString();
    }
}
