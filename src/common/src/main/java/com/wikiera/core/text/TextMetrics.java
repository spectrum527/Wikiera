package com.wikiera.core.text;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Plain text measurements in pixels, supplied by the active client font. */
public interface TextMetrics {
    /** Width of a single line. */
    int fontWidth(String text);

    /** Height of a single line without additional spacing. */
    int lineHeight();

    /** Longest prefix that fits within the given pixel width. */
    String plainSubstrByWidth(String text, int maxWidth);

    /** Wraps at natural line breaks, splitting an oversized word only when it cannot fit. */
    default List<String> wrapText(String text, int width) {
        if (text.indexOf('\n') < 0 && fontWidth(text) <= width) {
            return List.of(text);
        }
        List<String> lines = new ArrayList<>();
        BreakIterator breaks = BreakIterator.getLineInstance(Locale.ROOT);
        for (String line : text.split("\\r?\\n", -1)) {
            breaks.setText(line);
            int start = 0;
            do {
                int end = start + plainSubstrByWidth(line.substring(start), width).length();
                if (end == start && start < line.length()) {
                    // Even an extremely narrow column must advance by a whole code point.
                    end = line.offsetByCodePoints(start, 1);
                } else if (end < line.length() && !Character.isWhitespace(line.charAt(end))) {
                    int boundary = breaks.preceding(end + 1);
                    if (boundary > start) {
                        end = boundary;
                    }
                }
                lines.add(line.substring(start, end).stripTrailing());
                start = end;
                while (start < line.length() && Character.isWhitespace(line.charAt(start))) {
                    start++;
                }
            } while (start < line.length());
        }
        return lines;
    }
}
