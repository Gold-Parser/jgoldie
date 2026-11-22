package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.cgt.CgtWriter;
import com.github.rnapoles.jgoldie.exception.LanguageLoadException;
import com.github.rnapoles.jgoldie.exception.LanguageNotFoundException;
import com.github.rnapoles.jgoldie.model.LalrAction;
import com.github.rnapoles.jgoldie.model.LalrActionType;
import com.github.rnapoles.jgoldie.model.LalrState;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.model.LanguageValidator;
import com.github.rnapoles.jgoldie.model.SymbolType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class CgtLanguageLoaderTest {
    private final CgtLanguageLoader loader = new CgtLanguageLoader();

    @Test
    void loadsCalcMetadataAndTables() {
        Language calc = loader.load(TestLanguages.lang("calc.cgt"));

        assertEquals("Calc", calc.name());
        assertEquals("0.01", calc.version());
        assertEquals("GOLD Parser Builder and Nick Sabalausky", calc.author());
        assertEquals("Basic Calculator Grammar", calc.about());
        assertEquals(false, calc.caseSensitive());
        assertEquals(TestLanguages.lang("calc.cgt").toString(), calc.filename());

        assertEquals(14, calc.symbols().size());
        assertEquals(8, calc.charSets().size());
        assertEquals(10, calc.rules().size());
        assertEquals(9, calc.dfaStates().size());
        assertEquals(19, calc.lalrStates().size());
        assertEquals(10, calc.startSymbolIndex());
        assertEquals(0, calc.eofSymbolIndex());
        assertEquals(1, calc.errorSymbolIndex());
        assertEquals("<Add Exp>", calc.startSymbol().name());
        assertEquals(SymbolType.NON_TERMINAL, calc.startSymbol().type());
    }

    @Test
    void loadsEveryBundledLanguage() {
        for (String name : List.of("calc", "grm", "grmp", "tmpl", "dlex")) {
            Language language = loader.load(TestLanguages.lang(name + ".cgt"));
            assertTrue(LanguageValidator.validate(language).isEmpty(), name);
            assertTrue(language.rules().size() > 0, name);
        }
    }

    @Test
    void writeThenLoadPreservesEverything() {
        for (String name : List.of("calc", "grm", "tmpl", "dlex")) {
            Language original = loader.load(TestLanguages.lang(name + ".cgt"));
            Language copy = loader.load(CgtWriter.toBytes(original), "copy.cgt");

            assertEquals(original.name(), copy.name(), name);
            assertEquals(original.version(), copy.version(), name);
            assertEquals(original.author(), copy.author(), name);
            assertEquals(original.about(), copy.about(), name);
            assertEquals(original.caseSensitive(), copy.caseSensitive(), name);
            assertEquals(original.symbols(), copy.symbols(), name);
            assertEquals(original.charSets(), copy.charSets(), name);
            assertEquals(original.rules(), copy.rules(), name);
            assertEquals(original.dfaStates(), copy.dfaStates(), name);
            assertEquals(original.lalrStates(), copy.lalrStates(), name);
            assertEquals(original.startSymbolIndex(), copy.startSymbolIndex(), name);
            assertEquals(original.initialDfaState(), copy.initialDfaState(), name);
            assertEquals(original.initialLalrState(), copy.initialLalrState(), name);
        }
    }

    @Test
    void savedBytesAreStableAcrossASecondRoundTrip() {
        Language calc = loader.load(TestLanguages.lang("calc.cgt"));
        byte[] once = CgtWriter.toBytes(calc);
        byte[] twice = CgtWriter.toBytes(loader.load(once, "x"));
        assertEquals(Arrays.toString(once), Arrays.toString(twice));
    }

    @Test
    void saveToFileAndLoadBack() throws Exception {
        Path temp = Files.createTempFile("goldie", ".cgt");
        try {
            CgtWriter.save(loader.load(TestLanguages.lang("calc.cgt")), temp);
            assertEquals("Calc", loader.load(temp).name());
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Test
    void missingFileIsReportedAsNotFound() {
        LanguageNotFoundException e = assertThrows(LanguageNotFoundException.class,
                () -> loader.load(Path.of("lang/does-not-exist.cgt")));
        assertTrue(e.getMessage().contains("Not found"), e.getMessage());
    }

    @Test
    void rejectsWrongFileHeader() {
        byte[] bytes = "not a cgt file at all\0".getBytes(StandardCharsets.UTF_16LE);
        LanguageLoadException e = assertThrows(LanguageLoadException.class, () -> loader.load(bytes, "bad.cgt"));
        assertTrue(e.getMessage().contains("Unexpected filetype"), e.getMessage());
    }

    @Test
    void rejectsTruncatedFile() throws Exception {
        byte[] full = Files.readAllBytes(TestLanguages.lang("calc.cgt"));
        byte[] truncated = Arrays.copyOf(full, 150);
        LanguageLoadException e = assertThrows(LanguageLoadException.class, () -> loader.load(truncated, "cut.cgt"));
        assertTrue(e.getMessage().contains("cut.cgt"), e.getMessage());
    }

    @Test
    void rejectsEmptyFile() {
        assertThrows(LanguageLoadException.class, () -> loader.load(new byte[0], "empty.cgt"));
    }

    @Test
    void rejectsTablesWithDanglingIndices() throws Exception {
        Language calc = loader.load(TestLanguages.lang("calc.cgt"));
        // Point the first LALR state's first action at a state that does not exist.
        List<LalrState> broken = new java.util.ArrayList<>(calc.lalrStates());
        broken.set(0, new LalrState(List.of(new LalrAction(3, LalrActionType.SHIFT, 999))));
        Language bad = calc.toBuilder().lalrStates(broken).build();

        LanguageLoadException e = assertThrows(LanguageLoadException.class,
                () -> loader.load(CgtWriter.toBytes(bad), "dangling.cgt"));
        assertTrue(e.getMessage().contains("999"), e.getMessage());
    }

    @Test
    void symbolLookupAndRuleHelpers() {
        Language calc = loader.load(TestLanguages.lang("calc.cgt"));
        assertTrue(calc.isSymbolNameValid("Number"));
        assertTrue(!calc.isSymbolNameValid("Nope"));
        assertTrue(!calc.isSymbolNameAmbiguous("Number"));
        assertEquals(8, calc.ruleIdOf("<Value>", "Number"));
        assertEquals(0, calc.ruleIdOf("<Add Exp>", "<Add Exp>", "+", "<Mult Exp>"));
        assertEquals("<Value> ::= ( <Add Exp> )", calc.ruleToString(9));
        assertThrows(IllegalArgumentException.class, () -> calc.ruleIdOf("<Value>", "Number", "Number"));
        assertThrows(IllegalArgumentException.class, () -> calc.ruleIdOf("<Nope>"));
    }
}
