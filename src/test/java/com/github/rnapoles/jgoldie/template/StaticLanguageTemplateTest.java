package com.github.rnapoles.jgoldie.template;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.TestJavac;
import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.model.Language;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;

import com.github.rnapoles.jgoldie.template.pgt.PgtTemplateEngine;
import com.github.rnapoles.jgoldie.template.pgt.GeneratorOptions;
import com.github.rnapoles.jgoldie.template.pgt.ProgramTemplate;
import org.junit.jupiter.api.Test;

/**
 * Proves the {@code Java - Static Language} template actually works: it is expanded, the result is compiled with the
 * real JDK compiler, and the generated class is used through reflection to parse real input and report an error with
 * the new "Expected" list. This is the Java counterpart of the original Goldie tool "staticlang".
 */
class StaticLanguageTemplateTest {
    private static final ProgramTemplate TEMPLATE = ProgramTemplate.load(Path.of("templates", "Java_-_Static_Language.pgt"));
    private static final PgtTemplateEngine GENERATOR = new PgtTemplateEngine(GeneratorOptions.defaults().withLineSeparator("\n"));

    @Test
    void theTemplateHasNoWarningsAndDeclaresItsOwnHeader() {
        assertTrue(TEMPLATE.warnings().isEmpty(), TEMPLATE.warnings().toString());
        assertEquals("Java", TEMPLATE.header().language());
        assertEquals("java", TEMPLATE.header().fileExtension());
        assertEquals("Goldie for Java", TEMPLATE.header().systemVersion());
        assertTrue(TEMPLATE.header().notes().contains("staticlang"), TEMPLATE.header().notes());
    }

    @Test
    void generatedCodeForCalcCompilesAndParsesCorrectly() throws Exception {
        Language calc = new CgtLanguageLoader().load(Path.of("lang", "calc.cgt"));
        String code = GENERATOR.generate(TEMPLATE, calc, Path.of("Calc.java"));

        try (TestJavac javac = TestJavac.compile("Calc", code)) {
            Class<?> calcClass = javac.load("Calc");

            Object parseResult = callStatic(calcClass, "parse", "(1 + 2) * 3");
            Object root = callInstance(parseResult, "root");
            assertEquals("(1+2)*3", root.toString());

            Language language = (Language) callStatic(calcClass, "language");
            assertEquals(calc.symbols().size(), language.symbols().size());
            assertEquals(calc.rules().size(), language.rules().size());

            int ruleId = calcClass.getField("RULE_VALUE_LPAREN_RPAREN").getInt(null);
            assertEquals("<Value> ::= ( <Add Exp> )", calc.ruleToString(ruleId));
        }
    }

    @Test
    void generatedCodeReportsTheExpectedTokenList() throws Exception {
        Language calc = new CgtLanguageLoader().load(Path.of("lang", "calc.cgt"));
        String code = GENERATOR.generate(TEMPLATE, calc, Path.of("Calc2.java"));

        try (TestJavac javac = TestJavac.compile("Calc2", code)) {
            Class<?> calcClass = javac.load("Calc2");
            Method parse = calcClass.getMethod("parse", String.class);
            try {
                parse.invoke(null, "1 +");
                throw new AssertionError("expected an exception");
            } catch (InvocationTargetException e) {
                assertEquals("com.github.rnapoles.jgoldie.exception.UnexpectedTokenException", e.getCause().getClass().getName());
                assertTrue(e.getCause().getMessage().contains("Expected: '(', '-', Number"), e.getCause().getMessage());
            }
        }
    }

    @Test
    void generatedCodeForALargeGrammarCompilesDespiteTheJvmMethodSizeLimit() throws Exception {
        // dlex.cgt has 724 DFA states and 202 LALR states; without one method per state this would not compile.
        Language dlex = new CgtLanguageLoader().load(Path.of("lang", "dlex.cgt"));
        String code = GENERATOR.generate(TEMPLATE, dlex, Path.of("DLex.java"));
        assertTrue(code.length() > 1_000_000, "sanity: the large grammar really produces a lot of code");

        try (TestJavac javac = TestJavac.compile("DLex", code)) {
            Class<?> dlexClass = javac.load("DLex");
            Language language = (Language) callStatic(dlexClass, "language");
            assertEquals(dlex.dfaStates().size(), language.dfaStates().size());
            assertEquals(dlex.lalrStates().size(), language.lalrStates().size());
        }
    }

    @Test
    void theClassNameComesFromTheOutputFile() throws Exception {
        Language calc = new CgtLanguageLoader().load(Path.of("lang", "calc.cgt"));
        String code = GENERATOR.generate(TEMPLATE, calc, Path.of("MyGrammar.java"));
        assertTrue(code.contains("public final class MyGrammar"), code.lines().filter(l -> l.contains("class")).findFirst().orElse(""));
    }

    /** Calls a public static no-argument or single-String-argument method by reflection. */
    private static Object callStatic(Class<?> type, String method, Object... args) throws Exception {
        Class<?>[] paramTypes = args.length == 0 ? new Class<?>[0] : new Class<?>[] {String.class};
        return type.getMethod(method, paramTypes).invoke(null, args);
    }

    /** Calls a public no-argument instance method by reflection. */
    private static Object callInstance(Object target, String method) throws Exception {
        return target.getClass().getMethod(method).invoke(target);
    }
}
