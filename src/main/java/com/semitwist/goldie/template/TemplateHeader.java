package com.semitwist.goldie.template;

/**
 * The descriptive fields at the top of a template. All are informative except {@code fileExtension},
 * which names the file a skeleton program is saved as. Missing fields are empty strings.
 */
public record TemplateHeader(
        String templateName, String language, String engineName, String author, String fileExtension, String notes) {

    static TemplateHeader empty() {
        return new TemplateHeader("", "", "", "", "", "");
    }
}
