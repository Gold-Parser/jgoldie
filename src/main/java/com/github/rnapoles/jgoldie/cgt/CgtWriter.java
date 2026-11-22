package com.github.rnapoles.jgoldie.cgt;

import com.github.rnapoles.jgoldie.exception.LanguageLoadException;
import com.github.rnapoles.jgoldie.model.DfaEdge;
import com.github.rnapoles.jgoldie.model.DfaState;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.Rule;
import com.github.rnapoles.jgoldie.model.Symbol;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Serialises a {@link Language} as a GOLD CGT v1.0 file. */
public final class CgtWriter {

    private CgtWriter() {}

    public static void save(Language lang, Path file) {
        try {
            Files.write(file, toBytes(lang));
        } catch (IOException e) {
            throw new LanguageLoadException("Cannot write file: " + e.getMessage(), file.toString(), e);
        }
    }

    public static byte[] toBytes(Language lang) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeString(out, CgtReader.FILE_HEADER);

        writeRecord(out, CgtEntryType.PARAMETERS, List.of(
                new CgtValue.Str(lang.name()), new CgtValue.Str(lang.version()),
                new CgtValue.Str(lang.author()), new CgtValue.Str(lang.about()),
                new CgtValue.Bool(lang.caseSensitive()), new CgtValue.Int(lang.startSymbolIndex())));

        writeRecord(out, CgtEntryType.TABLE_COUNTS, List.of(
                new CgtValue.Int(lang.symbols().size()), new CgtValue.Int(lang.charSets().size()),
                new CgtValue.Int(lang.rules().size()), new CgtValue.Int(lang.dfaStates().size()),
                new CgtValue.Int(lang.lalrStates().size())));

        writeRecord(out, CgtEntryType.INITIAL_STATES, List.of(
                new CgtValue.Int(lang.initialDfaState()), new CgtValue.Int(lang.initialLalrState())));

        for (int i = 0; i < lang.charSets().size(); i++) {
            writeRecord(out, CgtEntryType.CHARACTER_SET, List.of(
                    new CgtValue.Int(i), new CgtValue.Str(lang.charSet(i).toRawChars())));
        }
        for (int i = 0; i < lang.symbols().size(); i++) {
            Symbol symbol = lang.symbol(i);
            String name = symbol.type() == SymbolType.NON_TERMINAL
                    ? symbol.name().substring(1, symbol.name().length() - 1)
                    : symbol.name();
            writeRecord(out, CgtEntryType.SYMBOLS, List.of(
                    new CgtValue.Int(i), new CgtValue.Str(name), new CgtValue.Int(symbol.type().code())));
        }
        for (int i = 0; i < lang.rules().size(); i++) {
            Rule rule = lang.rule(i);
            List<CgtValue> values = new ArrayList<>(List.of(
                    new CgtValue.Int(i), new CgtValue.Int(rule.symbolIndex()), new CgtValue.Empty()));
            rule.subSymbolIndices().forEach(id -> values.add(new CgtValue.Int(id)));
            writeRecord(out, CgtEntryType.RULES, values);
        }
        for (int i = 0; i < lang.dfaStates().size(); i++) {
            DfaState state = lang.dfaState(i);
            List<CgtValue> values = new ArrayList<>(List.of(
                    new CgtValue.Int(i), new CgtValue.Bool(state.accept()),
                    new CgtValue.Int(state.acceptSymbolIndex()), new CgtValue.Empty()));
            for (DfaEdge edge : state.edges()) {
                values.add(new CgtValue.Int(edge.charSetIndex()));
                values.add(new CgtValue.Int(edge.targetStateIndex()));
                values.add(new CgtValue.Empty());
            }
            writeRecord(out, CgtEntryType.DFA_STATES, values);
        }
        for (int i = 0; i < lang.lalrStates().size(); i++) {
            LalrState state = lang.lalrState(i);
            List<CgtValue> values = new ArrayList<>(List.of(new CgtValue.Int(i), new CgtValue.Empty()));
            for (LalrAction action : state.actions()) {
                values.add(new CgtValue.Int(action.symbolId()));
                values.add(new CgtValue.Int(action.type().code()));
                values.add(new CgtValue.Int(action.target()));
                values.add(new CgtValue.Empty());
            }
            writeRecord(out, CgtEntryType.LALR_STATES, values);
        }
        return out.toByteArray();
    }

    private static void writeRecord(ByteArrayOutputStream out, CgtEntryType type, List<CgtValue> values) {
        out.write('M');
        writeShort(out, values.size() + 1); // +1 for the entry-type byte
        out.write(CgtDataType.BYTE.code());
        out.write(type.code());
        values.forEach(v -> writeValue(out, v));
    }

    private static void writeValue(ByteArrayOutputStream out, CgtValue value) {
        out.write(value.type().code());
        switch (value) {
            case CgtValue.Empty e -> { }
            case CgtValue.Byte b -> out.write(b.value());
            case CgtValue.Bool b -> out.write(b.value() ? 1 : 0);
            case CgtValue.Int i -> {
                if (i.value() < Short.MIN_VALUE || i.value() > Short.MAX_VALUE) {
                    throw new LanguageLoadException(
                            "Value %d does not fit in the CGT format's 16-bit integers".formatted(i.value()));
                }
                writeShort(out, i.value());
            }
            case CgtValue.Str s -> writeString(out, s.value());
        }
    }

    private static void writeShort(ByteArrayOutputStream out, int value) {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
    }

    private static void writeString(ByteArrayOutputStream out, String value) {
        out.writeBytes((value + '\0').getBytes(StandardCharsets.UTF_16LE));
    }
}
