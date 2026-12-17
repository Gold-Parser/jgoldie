package com.github.rnapoles.jgoldie.tools;

import java.io.PrintStream;
import java.util.List;

/** One sub-command of the {@code jgoldie} tool (Command pattern). */
public interface Command {
    String name();

    String summary();

    /** @return the process exit code */
    int run(List<String> args, PrintStream out, PrintStream err);
}
