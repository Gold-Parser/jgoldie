package com.github.rnapoles.jgoldie.template.pgt;

/**
 * The descriptive fields at the top of a template. All are informative except {@code fileExtension},
 * which names the file a skeleton program is saved as. Missing fields are empty strings.
 *
 * <p>{@code systemVersion} ({@code ##SYSTEM-VERSION}) names the GOLD Parser engine the template is designed
 * to use. Like the other descriptive fields it is merely informative for now, but it may later be used to
 * categorize templates.
 *
 * <p>Checked against GOLD Parser Builder's own header model (its {@code TemplateHeader} class, read from the
 * project's decompiled reference, {@code TemplateHeader.cs}): it has exactly these same seven fields, named
 * the same way ({@code Name}, {@code Language}, {@code EngineName}, {@code SystemVersion}, {@code Author},
 * {@code FileExtension}, {@code Notes}), plus {@code TemplatePath} (here, that's {@link ProgramTemplate#source()}
 * instead) and an error code and message (here, a header that fails to parse is a thrown
 * {@link TemplateSyntaxException} instead of a value to check). No field was missing or needed renaming.
 */
public record TemplateHeader(
        String templateName, String language, String engineName, String systemVersion, String author,
        String fileExtension, String notes) {

    /** A header with every field empty. */
    public static TemplateHeader empty() {
        return new TemplateHeader("", "", "", "", "", "", "");
    }
}
