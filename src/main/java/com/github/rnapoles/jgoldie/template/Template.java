package com.github.rnapoles.jgoldie.template;

import com.github.rnapoles.jgoldie.template.pgt.TemplateHeader;
import java.util.List;
import java.util.Map;

/** A template that a {@link TemplateEngineInterface} has loaded: what is known about it before it is rendered. */
public interface Template {

    /** The descriptive fields; empty strings for those the template does not give. */
    TemplateHeader header();

    /** Things that are probably mistakes but do not stop the template from working. */
    List<String> warnings();

    /** Engine-specific settings worth showing in a description, by label, in display order. Empty by default. */
    default Map<String, String> settings() {
        return Map.of();
    }
}
