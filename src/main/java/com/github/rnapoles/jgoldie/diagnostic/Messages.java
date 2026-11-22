package com.github.rnapoles.jgoldie.diagnostic;

/** The wording of diagnostics, shared by the renderers. */
final class Messages {

    private Messages() {}

    /** The message with its list of expected tokens, shortened to {@code expectedLimit} names. */
    static String of(Diagnostic d, int expectedLimit) {
        if (d.expected().isEmpty() || !d.message().endsWith(expectedTail(d, 0))) {
            return d.message();
        }
        String head = d.message().substring(0, d.message().length() - expectedTail(d, 0).length());
        return head + expectedTail(d, expectedLimit);
    }

    private static String expectedTail(Diagnostic d, int limit) {
        return ". Expected: " + ExpectedList.join(d.expected(), limit);
    }

    /** The headline of a rich diagnostic: what was found and what was expected, in plain words. */
    static String headline(Diagnostic d, int expectedLimit) {
        if (d.expected().isEmpty()) {
            return d.message();
        }
        String found = d.kind() == Diagnostic.Kind.UNEXPECTED_EOF || d.found().isEmpty()
                ? "end of input" : "`" + oneLine(d.found()) + "`";
        return "expected " + readable(d, expectedLimit) + ", found " + found;
    }

    private static String readable(Diagnostic d, int limit) {
        var list = d.expected();
        boolean cut = limit > 0 && list.size() > limit;
        var shown = cut ? list.subList(0, limit) : list;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < shown.size(); i++) {
            if (i > 0) {
                sb.append(i == shown.size() - 1 && !cut ? " or " : ", ");
            }
            sb.append(shown.get(i).startsWith("'") && shown.get(i).length() > 2
                    ? "`" + shown.get(i).substring(1, shown.get(i).length() - 1).replace("''", "'") + "`"
                    : shown.get(i));
        }
        if (cut) {
            sb.append(", ... (").append(list.size() - limit).append(" more)");
        }
        return sb.toString();
    }

    static String oneLine(String text) {
        StringBuilder sb = new StringBuilder();
        text.codePoints().forEach(cp -> {
            if (cp == '\r' || cp == '\n') {
                sb.append(' ');
            } else if (!Character.isISOControl(cp)) {
                sb.appendCodePoint(cp);
            }
        });
        return sb.toString();
    }
}
