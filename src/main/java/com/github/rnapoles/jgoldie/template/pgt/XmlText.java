package com.github.rnapoles.jgoldie.template.pgt;

/** XML encoding for the {@code .XML} variables. */
public final class XmlText {

    private XmlText() {}

    /** Escapes the five XML special characters; anything outside printable ASCII becomes {@code &#N;}. */
    public static String encode(String text) {
        StringBuilder sb = new StringBuilder(text.length() + 8);
        text.codePoints().forEach(cp -> append(sb, cp));
        return sb.toString();
    }

    public static void append(StringBuilder sb, int codePoint) {
        switch (codePoint) {
            case '&' -> sb.append("&amp;");
            case '<' -> sb.append("&lt;");
            case '>' -> sb.append("&gt;");
            case '"' -> sb.append("&quot;");
            case '\'' -> sb.append("&apos;");
            default -> {
                if (codePoint >= 32 && codePoint <= 126) {
                    sb.append((char) codePoint);
                } else {
                    sb.append("&#").append(codePoint).append(';');
                }
            }
        }
    }
}
