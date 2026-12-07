package com.github.rnapoles.jgoldie.template;

import com.github.rnapoles.jgoldie.template.pgt.IdCase;
import com.github.rnapoles.jgoldie.template.pgt.IdentifierSettings;

/**
 * Identifier settings chosen by the caller that win over whatever a template says: each field that is not null
 * replaces the corresponding setting, wherever it comes from (a {@code .pgt} template's tags, or the defaults).
 */
public record IdentifierOverrides(
        IdCase idCase, String separator, String symbolPrefix, String rulePrefix, Boolean useRuleBody) {

    /** Overrides nothing. */
    public static IdentifierOverrides none() {
        return new IdentifierOverrides(null, null, null, null, null);
    }

    /** {@code settings} with every override applied. */
    public IdentifierSettings applyTo(IdentifierSettings settings) {
        return new IdentifierSettings(
                idCase != null ? idCase : settings.idCase(),
                separator != null ? separator : settings.separator(),
                symbolPrefix != null ? symbolPrefix : settings.symbolPrefix(),
                rulePrefix != null ? rulePrefix : settings.rulePrefix(),
                useRuleBody != null ? useRuleBody : settings.useRuleBody());
    }
}
