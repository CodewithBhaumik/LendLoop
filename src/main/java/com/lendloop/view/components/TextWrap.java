package com.lendloop.view.components;

import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.List;

/** Word-wrapping with an ellipsis on the last allowed line (like CSS line-clamp). */
public final class TextWrap {

    private TextWrap() {
    }

    public static List<String> lines(String text, FontMetrics fm, int width, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isBlank() || width <= 0) {
            return lines;
        }
        String[] words = text.trim().split("\\s+");
        StringBuilder line = new StringBuilder();
        int i = 0;
        while (i < words.length) {
            String candidate = line.length() == 0 ? words[i] : line + " " + words[i];
            if (fm.stringWidth(candidate) <= width || line.length() == 0) {
                line.setLength(0);
                line.append(candidate);
                i++;
            } else {
                lines.add(line.toString());
                line.setLength(0);
                if (lines.size() == maxLines - 1) {
                    break;
                }
            }
        }
        if (lines.size() < maxLines) {
            StringBuilder rest = new StringBuilder(line);
            for (; i < words.length; i++) {
                rest.append(rest.length() == 0 ? "" : " ").append(words[i]);
            }
            lines.add(ellipsize(rest.toString(), fm, width));
        }
        return lines;
    }

    public static String ellipsize(String text, FontMetrics fm, int width) {
        if (fm.stringWidth(text) <= width) {
            return text;
        }
        String ellipsis = "…";
        int end = text.length();
        while (end > 0 && fm.stringWidth(text.substring(0, end).trim() + ellipsis) > width) {
            end--;
        }
        return text.substring(0, end).trim() + ellipsis;
    }
}
