package net.minecraft.util;

import java.util.regex.Pattern;

public class StringUtils {
    private static String[] packedTextFragments;

    private static Pattern patternControlCode;

    public static String ticksToElapsedTime(int i) {
        int j = i / 20;
        int k = j / 60;
        j %= 60;
        return j < 10 ? k + ":0" + j : k + packedTextFragments[0] + j;
    }

    public static boolean isNullOrEmpty(String text) {
        return org.apache.commons.lang3.StringUtils.isEmpty(text);
    }

    public static String stripControlCodes(String text) {
        if (text == null) return null;
        int first = text.indexOf('\u00a7');
        if (first < 0) return text;
        int len = text.length();
        StringBuilder sb = new StringBuilder(len);
        sb.append(text, 0, first);
        for (int i = first; i < len; i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < len) {
                char code = text.charAt(i + 1);
                if ((code >= '0' && code <= '9')
                        || (code >= 'a' && code <= 'f') || (code >= 'A' && code <= 'F')
                        || (code >= 'k' && code <= 'o') || (code >= 'K' && code <= 'O')
                        || code == 'r' || code == 'R') {
                    i++;
                    continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    static {
        net.minecraft.util.StringUtils.packedTextFragments = new String[3];
        net.minecraft.util.StringUtils.packedTextFragments[0] = new String(":");
        net.minecraft.util.StringUtils.packedTextFragments[1] = new String("");
        net.minecraft.util.StringUtils.patternControlCode = Pattern.compile("(?i)\\u00A7[0-9A-FK-OR]");
    }
}
