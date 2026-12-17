package com.github.rnapoles.jgoldie.tools;

import com.github.rnapoles.jgoldie.GoldieInfo;
import com.github.rnapoles.jgoldie.exception.GoldieException;
import com.github.rnapoles.jgoldie.format.FormatException;
import com.github.rnapoles.jgoldie.format.GrammarFormatter;
import com.github.rnapoles.jgoldie.io.SourceReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Formats grammar ({@code .grm}) files: prints the result, rewrites the files, or checks them. */
public final class FmtCommand implements Command {

    private static final String HELP = """
            Formats GOLD grammar (.grm) files. Only white space changes: tokens and comments are kept as they are,
            and a definition the formatter does not understand (for example one with a lexical error) is left alone.

            Usage: jgoldie fmt [options] [file...]

            With one file the formatted text is printed to standard output. With no file, or '-', the text is read
            from standard input. Several files need --write or --check.

            Examples:
              jgoldie fmt lang/calc.grm                 print the formatted grammar
              jgoldie fmt --write lang/*.grm            rewrite the files that need it
              jgoldie fmt --check lang/*.grm            list the files that need it; exit code 1 if there are any
              cat calc.grm | jgoldie fmt                format standard input

            Style: the = and ::= of neighbouring definitions line up; continuation lines start with | under the
            operator; one space between the tokens of a rule; comments are kept; at most one blank line in a row;
            one line break at the end of the file; no trailing white space.

            Options:
              --help, /?            Displays this help screen
              -w, --write           Rewrite the files in place (only those that change)
              -c, --check           Don't write anything; list the files that need formatting and exit with 1 if any
              --eol <lf|crlf>       Use this line break style instead of the file's own
            Files keep their encoding (UTF-8, UTF-16 with a byte-order mark) and a UTF-8 byte-order mark.
            """;

    @Override public String name() { return "fmt"; }
    @Override public String summary() { return "Format grammar (.grm) files"; }

    @Override
    public int run(List<String> args, PrintStream out, PrintStream err) {
        Options options;
        try {
            options = new Options().flag("help", null).flag("write", "-w").flag("check", "-c")
                    .value("eol", null).parse(args);
        } catch (Options.UsageException e) {
            return ToolSupport.usageError(err, e.getMessage());
        }
        if (options.isSet("help")) {
            out.println(GoldieInfo.header("Fmt"));
            out.println();
            out.print(HELP);
            return 0;
        }
        String eol = null;
        if (options.isSet("eol")) {
            switch (options.get("eol", "").toLowerCase()) {
                case "lf" -> eol = "\n";
                case "crlf" -> eol = "\r\n";
                default -> {
                    return ToolSupport.usageError(err, "--eol must be lf or crlf.");
                }
            }
        }
        boolean write = options.isSet("write");
        boolean check = options.isSet("check");
        if (write && check) {
            return ToolSupport.usageError(err, "Use either --write or --check, not both.");
        }
        List<String> files = new ArrayList<>(options.positionals());
        boolean stdin = files.isEmpty() || files.equals(List.of("-"));
        if (stdin && (write || check)) {
            if (check) {
                return checkStdin(eol, err);
            }
            return ToolSupport.usageError(err, "--write needs files; standard input is printed to standard output.");
        }
        if (files.size() > 1 && !write && !check) {
            return ToolSupport.usageError(err, "More than one file needs --write or --check.");
        }
        GrammarFormatter formatter = new GrammarFormatter();
        try {
            if (stdin) {
                out.print(formatter.format(SourceReader.decode(System.in.readAllBytes(), "<stdin>"), eol));
                out.flush();
                return 0;
            }
            return formatFiles(formatter, files, eol, write, check, out, err);
        } catch (GoldieException | FormatException | IOException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private static int checkStdin(String eol, PrintStream err) {
        try {
            String text = SourceReader.decode(System.in.readAllBytes(), "<stdin>");
            if (!new GrammarFormatter().format(text, eol).equals(text)) {
                err.println("<stdin> needs formatting");
                return 1;
            }
            return 0;
        } catch (GoldieException | FormatException | IOException e) {
            err.println(e.getMessage());
            return 1;
        }
    }

    private static int formatFiles(GrammarFormatter formatter, List<String> files, String eol, boolean write,
                                   boolean check, PrintStream out, PrintStream err) {
        int exit = 0;
        for (String name : files) {
            Path path = Path.of(name);
            try {
                byte[] bytes = Files.readAllBytes(path);
                Encoding encoding = Encoding.of(bytes);
                String text = SourceReader.decode(bytes, name);
                String formatted = formatter.format(text, eol);
                boolean changed = !formatted.equals(text);
                if (check) {
                    if (changed) {
                        out.println(name);
                        exit = 1;
                    }
                } else if (write) {
                    if (changed) {
                        Files.write(path, encoding.encode(formatted));
                        out.println("Formatted " + name);
                    }
                } else {
                    out.print(formatted);
                }
            } catch (GoldieException | FormatException | IOException e) {
                err.println(name + ": " + e.getMessage());
                exit = 1;
            }
        }
        return exit;
    }

    /** The encoding a file was read in, so it can be written back the same way. */
    private record Encoding(Charset charset, byte[] bom) {
        static Encoding of(byte[] b) {
            if (b.length >= 3 && (b[0] & 0xFF) == 0xEF && (b[1] & 0xFF) == 0xBB && (b[2] & 0xFF) == 0xBF) {
                return new Encoding(StandardCharsets.UTF_8, new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
            }
            if (b.length >= 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xFE) {
                return new Encoding(StandardCharsets.UTF_16LE, new byte[] {(byte) 0xFF, (byte) 0xFE});
            }
            if (b.length >= 2 && (b[0] & 0xFF) == 0xFE && (b[1] & 0xFF) == 0xFF) {
                return new Encoding(StandardCharsets.UTF_16BE, new byte[] {(byte) 0xFE, (byte) 0xFF});
            }
            return new Encoding(StandardCharsets.UTF_8, new byte[0]);
        }

        byte[] encode(String text) {
            byte[] body = text.getBytes(charset);
            byte[] all = new byte[bom.length + body.length];
            System.arraycopy(bom, 0, all, 0, bom.length);
            System.arraycopy(body, 0, all, bom.length, body.length);
            return all;
        }
    }
}
