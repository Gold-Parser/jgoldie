package com.github.rnapoles.jgoldie;

/** Version and branding shared by the command-line tools. */
public final class GoldieInfo {
    public static final String VERSION = "0.9";
    public static final String COPYRIGHT = "Nick Sabalausky (original D version of Goldie)";

    private GoldieInfo() {}

    public static String header(String programName) {
        return "Goldie v%s - %s%nCopyright (c) %s%nSee LICENSE.txt for license info".formatted(VERSION, programName, COPYRIGHT);
    }
}
