package com.github.rnapoles.jgoldie.tools;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A minimal command-line option parser. Declare options first, then {@link #parse}.
 * Supports {@code --long value}, {@code --long=value}, {@code -s value}, flags, and positional arguments.
 */
final class Options {

    /** Thrown for any command-line mistake; the message is meant for the user. */
    static final class UsageException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        UsageException(String message) {
            super(message);
        }
    }

    private record Spec(String longName, boolean takesValue) {}

    private final Map<String, Spec> specs = new HashMap<>();
    private final Map<String, String> values = new HashMap<>();
    private final List<String> positionals = new ArrayList<>();

    /** @param shortName e.g. {@code "-l"}, or null */
    Options flag(String longName, String shortName) {
        return register(longName, shortName, false);
    }

    Options value(String longName, String shortName) {
        return register(longName, shortName, true);
    }

    private Options register(String longName, String shortName, boolean takesValue) {
        Spec spec = new Spec(longName, takesValue);
        specs.put("--" + longName, spec);
        if (shortName != null) {
            specs.put(shortName, spec);
        }
        return this;
    }

    Options parse(List<String> args) {
        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            if (arg.equals("/?")) {
                values.put("help", "true");
            } else if (arg.startsWith("-") && arg.length() > 1) {
                i = parseOption(args, i);
            } else {
                positionals.add(arg);
            }
        }
        return this;
    }

    private int parseOption(List<String> args, int i) {
        String arg = args.get(i);
        String inline = null;
        int eq = arg.indexOf('=');
        if (arg.startsWith("--") && eq > 0) {
            inline = arg.substring(eq + 1);
            arg = arg.substring(0, eq);
        }
        Spec spec = specs.get(arg);
        if (spec == null) {
            throw new UsageException("Unknown option: " + args.get(i));
        }
        if (!spec.takesValue()) {
            if (inline != null) {
                throw new UsageException("Option --%s does not take a value".formatted(spec.longName()));
            }
            values.put(spec.longName(), "true");
            return i;
        }
        if (inline != null) {
            values.put(spec.longName(), inline);
            return i;
        }
        if (i + 1 >= args.size()) {
            throw new UsageException("Option --%s requires a value".formatted(spec.longName()));
        }
        values.put(spec.longName(), args.get(i + 1));
        return i + 1;
    }

    boolean isSet(String longName) {
        return values.containsKey(longName);
    }

    String get(String longName, String defaultValue) {
        return values.getOrDefault(longName, defaultValue);
    }

    List<String> positionals() {
        return positionals;
    }
}
