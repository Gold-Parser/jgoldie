package com.github.rnapoles.jgoldie.template.pgt;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * A parsed GOLD Parser Builder program template ({@code .pgt}): the header fields plus a tree of text,
 * settings and blocks. Instances are immutable; expand one with {@link PgtTemplateEngine}.
 *
 * <pre>{@code
 * ProgramTemplate template = ProgramTemplate.load(Path.of("templates/C_-_Defines.pgt"));
 * String code = new PgtCodeGenerator().generate(template, language);
 * }</pre>
 */
public final class ProgramTemplate {
    private final String source;
    private final TemplateHeader header;
    private final List<TemplateNode> nodes;
    private final List<String> warnings;
    private final RenderSettings initialSettings;

    ProgramTemplate(String source, TemplateHeader header, List<TemplateNode> nodes, List<String> warnings) {
        this.source = source;
        this.header = header;
        this.nodes = List.copyOf(nodes);
        this.warnings = List.copyOf(warnings);
        this.initialSettings = leadingSettings(this.nodes);
    }

    /** Parses template text. {@code sourceName} (a file name, say) only appears in messages. */
    public static ProgramTemplate parse(String text, String sourceName) {
        return TemplateParser.parse(text, sourceName);
    }

    /**
     * Reads and parses a template file. Templates written for older versions of the Builder are usually
     * ISO-8859-1 / Windows-1252 rather than UTF-8, so the text is decoded as UTF-8 when it is valid UTF-8
     * (a byte-order mark is honoured) and as Windows-1252 otherwise.
     *
     * @throws TemplateSyntaxException if the template is malformed
     * @throws GoldieException         if the file cannot be read
     */
    public static ProgramTemplate load(Path file) {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(file);
        } catch (IOException e) {
            throw new GoldieException("Cannot read template '%s': %s".formatted(file, e.getMessage()), e);
        }
        return parse(decode(bytes), file.toString());
    }

    public static String decode(byte[] bytes) {
        return TemplateEncoding.decode(bytes);
    }

    /** The settings in effect at the start of the template: the defaults plus its leading setting tags. */
    private static RenderSettings leadingSettings(List<TemplateNode> nodes) {
        RenderSettings settings = RenderSettings.defaults();
        for (TemplateNode node : nodes) {
            if (node instanceof TemplateNode.Setting setting) {
                settings = settings.with(setting);
            } else {
                break;
            }
        }
        return settings;
    }

    /** Where the template came from (for messages). */
    public String source() { return source; }

    public TemplateHeader header() { return header; }

    /** The top-level nodes in order: text lines, settings and blocks. */
    public List<TemplateNode> nodes() { return nodes; }

    /** Things that are probably mistakes but do not stop the template from working, such as unknown tags. */
    public List<String> warnings() { return warnings; }

    /** The ID and delimiter settings declared in the template's header (what a user would see listed). */
    public RenderSettings initialSettings() { return initialSettings; }
}
