package com.github.rnapoles.jgoldie.template;

import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.template.pebble.PebbleTemplateEngine;
import com.github.rnapoles.jgoldie.template.pgt.PgtTemplateEngine;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeSet;

/** The template engines that are available, found by the extension of a template file. */
public final class TemplateEngineRegistry {
    private final List<TemplateEngineInterface> engines;

    public TemplateEngineRegistry(List<TemplateEngineInterface> engines) {
        this.engines = List.copyOf(engines);
    }

    /** Pebble ({@code .peb}, {@code .pebble}) and GOLD program templates ({@code .pgt}). */
    public static TemplateEngineRegistry standard() {
        return new TemplateEngineRegistry(List.of(new PebbleTemplateEngine(), new PgtTemplateEngine()));
    }

    /** The engine for the template file, if any engine handles its extension (ignoring case). */
    public Optional<TemplateEngineInterface> find(Path templateFile) {
        String extension = extensionOf(templateFile);
        return engines.stream().filter(engine -> engine.fileExtensions().contains(extension)).findFirst();
    }

    /** @throws GoldieException if no engine handles the file's extension */
    public TemplateEngineInterface require(Path templateFile) {
        return find(templateFile).orElseThrow(() -> new GoldieException(
                "Unsupported template '%s' (supported: %s)".formatted(templateFile, supportedExtensions())));
    }

    /** Every handled extension with its dot, sorted, e.g. {@code .peb, .pebble, .pgt}. */
    public String supportedExtensions() {
        TreeSet<String> all = new TreeSet<>();
        engines.forEach(engine -> engine.fileExtensions().forEach(e -> all.add("." + e)));
        return String.join(", ", all);
    }

    private static String extensionOf(Path file) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
