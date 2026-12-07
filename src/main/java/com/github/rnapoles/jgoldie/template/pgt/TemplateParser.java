package com.github.rnapoles.jgoldie.template.pgt;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the text of a {@code .pgt} file into a tree of {@link TemplateNode}s.
 *
 * <p>A line is a tag only if, ignoring surrounding whitespace, it starts with {@code ##} followed by a name
 * this format defines; anything else (including {@code ##} used in, say, a C macro) is ordinary text.
 * GOLD Parser Builder's own parser is stricter here — a tag must start the line with no leading whitespace
 * at all, read from the project's decompiled reference, {@code ProgramTemplate.cs} — but no template this
 * project ships ever indents a tag, and tolerating it does no harm to real templates, so this is a
 * deliberate, documented difference rather than an oversight.
 *
 * <p>Two things below <em>are</em> taken directly from that reference, because they change what a
 * well-formed template actually means: {@link #SYNONYMS}, the small set of alternate tag spellings GOLD
 * itself accepts, and the trimming {@link #unquote} does to a quoted value's contents.
 */
final class TemplateParser {
    private static final Pattern TAG = Pattern.compile("^\\s*##([A-Za-z][A-Za-z-]*)(?:\\s+(.*))?$");
    private static final Pattern LOOKS_LIKE_TAG = Pattern.compile("^\\s*##[A-Za-z]");

    /**
     * Alternate spellings GOLD Parser Builder accepts for some tags ({@code IsGlobalName} / the tag-reading
     * switch in {@code ProgramTemplate.cs}): {@code PROPERTIES} for {@code PARAMETERS}, and {@code PRODUCTIONS}
     * for {@code RULES} (with its table and sub-block forms). Applied, with their {@code END-} forms, before
     * any other lookup, so the rest of this class only ever sees the canonical name.
     */
    private static final Map<String, String> SYNONYMS = Map.of(
            "PROPERTIES", "PARAMETERS", "END-PROPERTIES", "END-PARAMETERS",
            "PRODUCTIONS", "RULES", "END-PRODUCTIONS", "END-RULES",
            "PRODUCTION-TABLE", "RULE-TABLE", "END-PRODUCTION-TABLE", "END-RULE-TABLE",
            "PRODUCTION-SYMBOLS", "RULE-SYMBOLS", "END-PRODUCTION-SYMBOLS", "END-RULE-SYMBOLS");

    private record Line(String text, boolean terminated, int number) {}

    private record Tag(String name, String argument) {}

    /** A block that has been opened but not yet closed. */
    private static final class OpenBlock {
        final BlockType type;
        final int line;
        final List<TemplateNode.Setting> settings = new ArrayList<>();
        final List<TemplateNode> body = new ArrayList<>();

        OpenBlock(BlockType type, int line) {
            this.type = type;
            this.line = line;
        }
    }

    private final String source;
    private final List<String> warnings = new ArrayList<>();
    private final List<TemplateNode> topLevel = new ArrayList<>();
    private final Deque<OpenBlock> open = new ArrayDeque<>();

    private String templateName = "";
    private String language = "";
    private String engineName = "";
    private String systemVersion = "";
    private String author = "";
    private String fileExtension = "";
    private String notes = "";

    private TemplateParser(String source) {
        this.source = source;
    }

    static ProgramTemplate parse(String text, String source) {
        return new TemplateParser(source).run(text);
    }

    private ProgramTemplate run(String text) {
        List<Line> lines = split(text);
        int notesStart = -1;
        StringBuilder notesText = new StringBuilder();

        for (Line line : lines) {
            Optional<Tag> tag = tagOf(line.text());

            if (notesStart >= 0) {
                if (tag.isPresent() && tag.get().name().equals("END-NOTES")) {
                    notes = notesText.toString();
                    notesStart = -1;
                } else {
                    if (notesText.length() > 0) {
                        notesText.append('\n');
                    }
                    notesText.append(line.text());
                }
                continue;
            }
            if (tag.isEmpty()) {
                addText(line);
            } else if (tag.get().name().equals("NOTES") && tag.get().argument().isEmpty()) {
                requireTopLevel(tag.get(), line);
                notesStart = line.number();
                notesText.setLength(0);
            } else {
                handle(tag.get(), line);
            }
        }

        if (notesStart >= 0) {
            throw error(notesStart, "##NOTES block is never closed (missing ##END-NOTES)");
        }
        if (!open.isEmpty()) {
            OpenBlock unclosed = open.peek();
            throw error(unclosed.line, "%s block is never closed (missing %s)"
                    .formatted(unclosed.type.startTag(), unclosed.type.endTag()));
        }
        TemplateHeader header = new TemplateHeader(templateName, language, engineName, systemVersion, author, fileExtension, notes);
        return new ProgramTemplate(source, header, topLevel, warnings);
    }

    // ---- tags --------------------------------------------------------------------------------------

    private Optional<Tag> tagOf(String text) {
        Matcher matcher = TAG.matcher(text);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        String upperName = SettingType.normalise(matcher.group(1));
        String name = SYNONYMS.getOrDefault(upperName, upperName);
        String argument = matcher.group(2) == null ? "" : matcher.group(2).strip();
        return isKnownTag(name) ? Optional.of(new Tag(name, argument)) : Optional.empty();
    }

    private static boolean isKnownTag(String name) {
        return switch (name) {
            case "TEMPLATE-NAME", "LANGUAGE", "ENGINE-NAME", "SYSTEM-VERSION", "AUTHOR", "FILE-EXTENSION", "NOTES", "END-NOTES" -> true;
            default -> SettingType.forTag(name).isPresent()
                    || BlockType.forStartTag(name).isPresent()
                    || BlockType.forEndTag(name).isPresent();
        };
    }

    private void handle(Tag tag, Line line) {
        String name = tag.name();
        Optional<BlockType> start = BlockType.forStartTag(name);
        Optional<BlockType> end = BlockType.forEndTag(name);
        Optional<SettingType> setting = SettingType.forTag(name);

        if (start.isPresent()) {
            startBlock(start.get(), tag, line);
        } else if (end.isPresent()) {
            endBlock(end.get(), line);
        } else if (setting.isPresent()) {
            addSetting(setting.get(), tag, line);
        } else if (name.equals("END-NOTES")) {
            throw error(line.number(), "##END-NOTES without a matching ##NOTES");
        } else {
            requireTopLevel(tag, line);
            setHeaderField(name, unquote(tag.argument()));
        }
    }

    private void setHeaderField(String name, String value) {
        switch (name) {
            case "TEMPLATE-NAME" -> templateName = value;
            case "LANGUAGE" -> language = value;
            case "ENGINE-NAME" -> engineName = value;
            case "SYSTEM-VERSION" -> systemVersion = value;
            case "AUTHOR" -> author = value;
            case "FILE-EXTENSION" -> fileExtension = value.startsWith(".") ? value.substring(1) : value;
            case "NOTES" -> notes = value;
            default -> throw new IllegalStateException(name);
        }
    }

    private void requireTopLevel(Tag tag, Line line) {
        if (!open.isEmpty()) {
            throw error(line.number(), "##%s is a template header tag and cannot be used inside %s (opened on line %d)"
                    .formatted(tag.name(), open.peek().type.startTag(), open.peek().line));
        }
    }

    private void startBlock(BlockType type, Tag tag, Line line) {
        BlockType parent = open.isEmpty() ? null : open.peek().type;
        if (!type.canNestIn(parent)) {
            throw error(line.number(), parent == null
                    ? "%s must be inside its enclosing block".formatted(type.startTag())
                    : "%s cannot be used inside %s (opened on line %d)"
                            .formatted(type.startTag(), parent.startTag(), open.peek().line));
        }
        if (!tag.argument().isEmpty()) {
            warnings.add("%s(%d): text after %s is ignored".formatted(source, line.number(), type.startTag()));
        }
        open.push(new OpenBlock(type, line.number()));
    }

    private void endBlock(BlockType type, Line line) {
        if (open.isEmpty()) {
            throw error(line.number(), "%s without a matching %s".formatted(type.endTag(), type.startTag()));
        }
        OpenBlock current = open.peek();
        if (current.type != type) {
            throw error(line.number(), "%s does not match %s opened on line %d (expected %s)"
                    .formatted(type.endTag(), current.type.startTag(), current.line, current.type.endTag()));
        }
        open.pop();
        TemplateNode.Block block = new TemplateNode.Block(current.type, current.settings, current.body, current.line);
        currentBody().add(block);
    }

    private void addSetting(SettingType type, Tag tag, Line line) {
        String value = unquote(tag.argument());
        TemplateNode.Setting setting = new TemplateNode.Setting(type, value, line.number());
        if (open.isEmpty()) {
            topLevel.add(setting);
        } else {
            open.peek().settings.add(setting);
        }
    }

    private void addText(Line line) {
        if (LOOKS_LIKE_TAG.matcher(line.text()).find()) {
            warnings.add("%s(%d): '%s' is not a known tag; it is treated as text"
                    .formatted(source, line.number(), line.text().strip()));
        }
        currentBody().add(new TemplateNode.Text(line.text(), line.terminated(), line.number()));
    }

    private List<TemplateNode> currentBody() {
        return open.isEmpty() ? topLevel : open.peek().body;
    }

    private TemplateSyntaxException error(int line, String message) {
        return new TemplateSyntaxException(source, line, message);
    }

    // ---- text helpers --------------------------------------------------------------------------------

    /**
     * Removes the single quotes around a tag value; an unquoted value is used as written. Matching GOLD's own
     * {@code CleanValue}, the text between the quotes is stripped too, so {@code ##DELIMITER ' '} is an
     * <em>empty</em> delimiter, not a one-space one — a real quirk of the reference implementation, not a
     * guess, so a template written for real GOLD behaves the same way here.
     */
    static String unquote(String argument) {
        if (argument.length() >= 2 && argument.charAt(0) == '\'' && argument.charAt(argument.length() - 1) == '\'') {
            return argument.substring(1, argument.length() - 1).strip();
        }
        return argument;
    }

    /** Splits on {@code \r\n}, {@code \n} and {@code \r}, remembering whether the last line had a terminator. */
    private static List<Line> split(String text) {
        List<Line> lines = new ArrayList<>();
        int start = 0;
        int number = 1;
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\r') {
                lines.add(new Line(text.substring(start, i), true, number++));
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                start = i + 1;
            }
            i++;
        }
        if (start < text.length()) {
            lines.add(new Line(text.substring(start), false, number));
        }
        return lines;
    }
}
