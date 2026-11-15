package com.semitwist.goldie.template;

/**
 * The descriptive fields at the top of a template. All are informative except {@code fileExtension},
 * which names the file a skeleton program is saved as. Missing fields are empty strings.
 *
 * <p>{@code systemVersion} ({@code ##SYSTEM-VERSION}) names the GOLD Parser engine the template is designed
 * to use. Like the other descriptive fields it is merely informative for now, but it may later be used to
 * categorize templates.
 */
public record TemplateHeader(
        String templateName, String language, String engineName, String systemVersion, String author,
        String fileExtension, String notes) {

    /** A header with every field empty. */
    public static TemplateHeader empty() {
        return new TemplateHeader("", "", "", "", "", "", "");
    }
}
