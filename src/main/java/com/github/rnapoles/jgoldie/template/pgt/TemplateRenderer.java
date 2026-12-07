package com.github.rnapoles.jgoldie.template.pgt;

import com.github.rnapoles.jgoldie.model.Language;
import com.github.rnapoles.jgoldie.template.IdentifierOverrides;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Expands one template for one grammar (an interpreter over the template tree). A renderer is used once:
 * it keeps the output being built and a cache of generated identifiers.
 */
final class TemplateRenderer {
    private final Language language;
    private final String lineSeparator;
    private final Path outputFile;
    private final Map<BlockType, BlockBinding> bindings = BlockBindings.standard();
    private final Map<IdentifierSettings, Identifiers> identifiers = new HashMap<>();
    private final StringBuilder out = new StringBuilder();

    private final IdentifierOverrides overrides;

    TemplateRenderer(Language language, String lineSeparator, Path outputFile) {
        this(language, lineSeparator, outputFile, IdentifierOverrides.none());
    }

    TemplateRenderer(Language language, String lineSeparator, Path outputFile, IdentifierOverrides overrides) {
        this.overrides = overrides;
        this.language = language;
        this.lineSeparator = lineSeparator;
        this.outputFile = outputFile;
    }

    String render(ProgramTemplate template) {
        renderNodes(template.nodes(), VariableScope.root(), RenderSettings.defaults());
        return out.toString();
    }

    /**
     * Top-level setting tags take effect from where they appear. (Settings inside a block were already
     * collected on the block, so they never occur in a block's body.)
     */
    private void renderNodes(List<TemplateNode> nodes, VariableScope scope, RenderSettings initial) {
        RenderSettings settings = initial;
        for (TemplateNode node : nodes) {
            switch (node) {
                case TemplateNode.Text text -> {
                    out.append(VariableExpander.expand(text.content(), scope));
                    if (text.terminated()) {
                        out.append(lineSeparator);
                    }
                }
                case TemplateNode.Setting setting -> settings = settings.with(setting);
                case TemplateNode.Block block -> renderBlock(block, scope, settings);
            }
        }
    }

    private void renderBlock(TemplateNode.Block block, VariableScope scope, RenderSettings inherited) {
        RenderSettings settings = inherited.withAll(block.settings());
        BlockBinding binding = bindings.get(block.type());
        Supplier<Identifiers> ids = () -> identifiersFor(settings);

        BlockBinding.Context tableContext = new BlockBinding.Context(language, settings, ids, outputFile, scope);
        VariableScope outer = scope;
        Map<String, Supplier<String>> tableVariables = binding.tableVariables(tableContext);
        if (block.type().isLoop() && !tableVariables.isEmpty()) {
            outer = new VariableScope(scope, null, tableVariables);
        }

        List<BlockBinding.Row> rows = binding.rows(new BlockBinding.Context(language, settings, ids, outputFile, outer));
        for (int i = 0; i < rows.size(); i++) {
            Map<String, Supplier<String>> variables = new HashMap<>(rows.get(i).variables());
            if (block.type().isLoop()) {
                variables.put("delimiter", delimiterFor(settings.delimiter(), i == rows.size() - 1));
            }
            renderNodes(block.body(), new VariableScope(outer, rows.get(i).entity(), variables), settings);
        }
    }

    /** The delimiter between items; after the last item it becomes as many spaces, so columns still line up. */
    private static Supplier<String> delimiterFor(String delimiter, boolean last) {
        String value = last ? " ".repeat(delimiter.length()) : delimiter;
        return () -> value;
    }

    private Identifiers identifiersFor(RenderSettings settings) {
        return identifiers.computeIfAbsent(overrides.applyTo(settings.identifierSettings()),
                key -> IdentifierGenerator.generate(language, key));
    }
}
