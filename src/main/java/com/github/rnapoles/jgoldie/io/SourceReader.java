package com.github.rnapoles.jgoldie.io;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.exception.InvalidUtfSequence;
import com.github.rnapoles.jgoldie.lexer.LineIndex;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reads source text, honouring UTF-8 / UTF-16 byte-order marks and rejecting malformed input. */
public final class SourceReader {

    private SourceReader() {}

    public static String readFile(Path path) {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(path);
        } catch (IOException e) {
            throw new GoldieException("Cannot read file '%s': %s".formatted(path, e.getMessage()), e);
        }
        return decode(bytes, path.toString());
    }

    /**
     * @throws InvalidUtfSequence (with line and column) if the bytes are not valid in the detected encoding
     */
    public static String decode(byte[] bytes, String filename) {
        Charset charset = StandardCharsets.UTF_8;
        int offset = 0;
        if (startsWith(bytes, 0xEF, 0xBB, 0xBF)) {
            offset = 3;
        } else if (startsWith(bytes, 0xFF, 0xFE)) {
            charset = StandardCharsets.UTF_16LE;
            offset = 2;
        } else if (startsWith(bytes, 0xFE, 0xFF)) {
            charset = StandardCharsets.UTF_16BE;
            offset = 2;
        }

        CharsetDecoder decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        ByteBuffer in = ByteBuffer.wrap(bytes, offset, bytes.length - offset);
        CharBuffer out = CharBuffer.allocate(bytes.length - offset + 1);
        var result = decoder.decode(in, out, true);
        if (result.isError()) {
            throw invalid(decoder, bytes, offset, in.position(), filename);
        }
        result = decoder.flush(out);
        if (result.isError()) {
            throw invalid(decoder, bytes, offset, in.position(), filename);
        }
        out.flip();
        return out.toString();
    }

    private static InvalidUtfSequence invalid(CharsetDecoder decoder, byte[] bytes, int start, int errorAt, String filename) {
        String valid;
        try {
            valid = decoder.charset().newDecoder().decode(ByteBuffer.wrap(bytes, start, errorAt - start)).toString();
        } catch (CharacterCodingException e) {
            valid = "";
        }
        LineIndex lines = new LineIndex(valid);
        return new InvalidUtfSequence(filename, lines.lineOf(valid.length()), lines.columnOf(valid.length()));
    }

    private static boolean startsWith(byte[] bytes, int... prefix) {
        if (bytes.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if ((bytes[i] & 0xFF) != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
