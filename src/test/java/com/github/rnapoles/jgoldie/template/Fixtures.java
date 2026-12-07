package com.github.rnapoles.jgoldie.template;

import com.github.rnapoles.jgoldie.cgt.CgtLanguageLoader;
import com.github.rnapoles.jgoldie.grmc.GrammarCompiler;
import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.pgt.PgtTemplateEngine;
import com.github.rnapoles.jgoldie.template.pgt.GeneratorOptions;
import com.github.rnapoles.jgoldie.template.pgt.ProgramTemplate;

import java.nio.file.Path;

/** Shared test inputs. Tests run from the project root. */
final class Fixtures {

    private Fixtures() {}

    static Language cgt(String name) {
        return new CgtLanguageLoader().load(Path.of("lang", name + ".cgt"));
    }

    static Language calc() {
        // Compiled from the grammar, not read from lang/calc.cgt: .cgt files are git-ignored build output, so a stale
        // one (symbols in another order) must not break tests that look at symbol and state numbers.
        return new com.github.rnapoles.jgoldie.grmc.GrammarCompiler().compileFile(Path.of("lang", "calc.grm")).language();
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
        return new PgtTemplateEngine(GeneratorOptions.defaults().withLineSeparator("\n")).generate(template, language);
    }
}
