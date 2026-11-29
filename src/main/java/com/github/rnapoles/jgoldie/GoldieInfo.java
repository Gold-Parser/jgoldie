package com.github.rnapoles.jgoldie;

/**
 * Version and branding shared by the command-line tools.
 * 
 * @author Reinier Nápoles Martínez (Java port and enhancements)
 */
public final class GoldieInfo {
    public static final String VERSION = "1.0";
    public static final String ORIGINAL_AUTHOR = "Nick Sabalausky (original D version of Goldie)";
    public static final String JAVA_PORT_AUTHOR = "Reinier Nápoles Martínez";

    private GoldieInfo() {}

    public static String header(String programName) {
        return "JGoldie v%s - %s%nCopyright (c) %s%nJava port and enhancements by %s%n".formatted(
            VERSION, programName, ORIGINAL_AUTHOR, JAVA_PORT_AUTHOR);
    }
}
