package com.semitwist.goldie.template;

import com.semitwist.goldie.cgt.CgtLanguageLoader;
import com.semitwist.goldie.grmc.GrammarCompiler;
import com.semitwist.goldie.model.Language;
import java.nio.file.Path;

/** Shared test inputs. Tests run from the project root. */
final class Fixtures {

    private Fixtures() {}

    static Language cgt(String name) {
        return new CgtLanguageLoader().load(Path.of("lang", name + ".cgt"));
    }

    static Language calc() {
        return cgt("calc");
    }

    static Path template(String name) {
        return Path.of("templates", name + ".pgt");
    }

    static ProgramTemplate loadTemplate(String name) {
        return ProgramTemplate.load(template(name));
    }

    static Language compile(String... lines) {
        return new GrammarCompiler().compile(String.join("\n", lines) + "\n", "t.grm").language();
    }

    /** The grammar used for the examples in the format description. */
    static Language simple() {
        return compile(
                "\"Name\" = 'Simple'",
                "\"Start Symbol\" = <Stms>",
                "Id = {Letter}+",
                "<Stms> ::= <Stm> <Stms> | <Stm>",
                "<Stm> ::= if <Exp> then <Stms> end | Read Id | Write <Exp>",
                "<Exp> ::= Id '+' <Exp> | Id '-' <Exp> | Id");
    }

    /** Expands template text with LF line endings. */
    static String expand(String templateText, Language language) {
        ProgramTemplate template = ProgramTemplate.parse(templateText, "inline.pgt");
        return new CodeGenerator(GeneratorOptions.defaults().withLineSeparator("\n")).generate(template, language);
    }
}
