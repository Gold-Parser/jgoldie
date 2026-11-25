package com.github.rnapoles.jgoldie.lint;

import com.github.rnapoles.jgoldie.lexer.LineIndex;
import com.github.rnapoles.jgoldie.lint.GrammarLinter.Finding;
import com.github.rnapoles.jgoldie.token.SourceSpan;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds where in a grammar's text the symbol a lint {@link Finding} is defined. */
public final class FindingLocator {
    private final String source;
    private final String file;
    private final LineIndex lines;

    public FindingLocator(String source, String file) {
        this.source = source;
        this.file = file;
        this.lines = new LineIndex(source);
    }

    /** The definition of the finding's symbol; an empty span at the top of the file if it has none or is not found. */
    public SourceSpan locate(Finding f) {
        if (f.symbol() == null) {
            return top();
        }
        String name = f.symbol();
        Pattern pattern;
        if (name.startsWith("<")) {
            pattern = Pattern.compile("(?im)^[ \\t]*(" + Pattern.quote(name) + ")[ \\t]*::=");
        } else {
            pattern = Pattern.compile("(?m)^[ \\t]*(" + Pattern.quote(name) + ")[ \\t]*=");
        }
        Matcher m = pattern.matcher(source);
        if (m.find()) {
            return span(m.start(1), m.end(1));
        }
        // a virtual terminal is named inside the "Virtual Terminals" parameter
        Matcher virtual = Pattern.compile("(?im)^[ \\t]*\"Virtual Terminals\"[^\\r\\n]*").matcher(source);
        if (virtual.find()) {
            Matcher inLine = Pattern.compile("(?<![\\w.-])'?" + Pattern.quote(name) + "'?(?![\\w.-])")
                    .matcher(virtual.group());
            if (inLine.find()) {
                return span(virtual.start() + inLine.start(), virtual.start() + inLine.end());
            }
        }
        return top();
    }

    private SourceSpan top() {
        return span(0, 0);
    }

    private SourceSpan span(int start, int end) {
        return new SourceSpan(file, lines.lineOf(start), lines.columnOf(start), start, end,
                lines.lineOf(end), lines.columnOf(end));
    }
}
