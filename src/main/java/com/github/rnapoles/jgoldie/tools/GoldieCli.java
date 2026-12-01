package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.samples.CalculatorSample;
import com.github.rnapoles.jgoldie.samples.GenericParseSample;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Entry point: {@code goldie <command> [args]}. Commands are looked up in a registry (Command pattern). */
public final class GoldieCli {
    private final Map<String, Command> commands = new LinkedHashMap<>();

    public GoldieCli(List<Command> commandList) {
        commandList.forEach(c -> commands.put(c.name(), c));
    }

    public static GoldieCli standard() {
        return new GoldieCli(List.of(
                new ParseCommand(), new LexCommand(), new FmtCommand(), new LspCommand(), new DumpCgtCommand(), new InspectCgtCommand(), new Cgt2GrmCommand(), new LintCommand(), new GrmcCommand(), new GrmcAllCommand(), new SkeletonCommand(), new PebbleCommand(), new PgtToPebbleCommand(),
                new CalculatorSample(), new GenericParseSample()));
    }

    public int run(List<String> args, PrintStream out, PrintStream err) {
        if (args.isEmpty() || args.get(0).equals("--help") || args.get(0).equals("-h")) {
            printUsage(out);
            return args.isEmpty() ? 1 : 0;
        }
        if (args.get(0).equals("--version")) {
            out.println("Goldie " + GoldieInfo.VERSION);
            return 0;
        }
        Command command = commands.get(args.get(0));
        if (command == null) {
            err.println("Unknown command: " + args.get(0));
            printUsage(err);
            return 1;
        }
        return command.run(new ArrayList<>(args.subList(1, args.size())), out, err);
    }

    private void printUsage(PrintStream stream) {
        stream.println(GoldieInfo.header("GOLD engine for Java"));
        stream.println();
        stream.println("Usage: goldie <command> [options]");
        stream.println();
        stream.println("Commands:");
        commands.values().forEach(c -> stream.printf("  %-12s %s%n", c.name(), c.summary()));
        stream.println();
        stream.println("Run 'goldie <command> --help' for details.");
    }

    public static void main(String[] args) {
        int code;
        try (ConsoleEncoding console = ConsoleEncoding.open()) {
            code = standard().run(List.of(args), console.out(), console.err());
        }
        System.exit(code);
    }
}
