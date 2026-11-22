package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.exception.InvalidUtfSequence;
import com.github.rnapoles.jgoldie.io.SourceReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class SourceReaderTest {

    @Test
    void decodesPlainUtf8() {
        assertEquals("héllo ☃", SourceReader.decode("héllo ☃".getBytes(StandardCharsets.UTF_8), "f"));
    }

    @Test
    void stripsUtf8Bom() {
        byte[] bytes = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'a', 'b'};
        assertEquals("ab", SourceReader.decode(bytes, "f"));
    }

    @Test
    void decodesUtf16WithBom() {
        byte[] le = {(byte) 0xFF, (byte) 0xFE, 'a', 0, 'b', 0};
        byte[] be = {(byte) 0xFE, (byte) 0xFF, 0, 'a', 0, 'b'};
        assertEquals("ab", SourceReader.decode(le, "f"));
        assertEquals("ab", SourceReader.decode(be, "f"));
    }

    @Test
    void reportsPositionOfMalformedUtf8() {
        byte[] bytes = {'a', 'b', '\n', 'c', (byte) 0xFF, 'd'};
        InvalidUtfSequence e = assertThrows(InvalidUtfSequence.class, () -> SourceReader.decode(bytes, "f.txt"));
        assertEquals("f.txt(2:2): Invalid UTF Sequence", e.getMessage());
    }

    @Test
    void rejectsTruncatedMultiByteSequence() {
        byte[] bytes = {'a', (byte) 0xE2, (byte) 0x98}; // first two bytes of a three-byte character
        assertThrows(InvalidUtfSequence.class, () -> SourceReader.decode(bytes, "f"));
    }

    @Test
    void readsFiles() throws Exception {
        Path file = Files.createTempFile("goldie", ".txt");
        try {
            Files.writeString(file, "x\ny");
            assertEquals("x\ny", SourceReader.readFile(file));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void missingFileIsAGoldieException() {
        assertThrows(GoldieException.class, () -> SourceReader.readFile(Path.of("no/such/file.txt")));
    }
}
