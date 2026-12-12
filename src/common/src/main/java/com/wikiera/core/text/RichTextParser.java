package com.wikiera.core.text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

/**
 * Fault-tolerant parser for Wikiera inline rich text.
 *
 * <p>Supports:
 * <ul>
 *   <li>{@code §<link;target;label>} (extra whitespace tolerated; {@code label} optional)</li>
 *   <li>{@code §<key;bind>} (extra whitespace tolerated)</li>
 *   <li>{@code §<item;ns:item_id>} (extra whitespace tolerated)</li>
 *   <li>Standard Minecraft {@code §} color and formatting codes ({@code 0-9, a-f, k-o, r})</li>
 * </ul>
 *
 * <p>Malformed, unknown, or unclosed directives never throw and never corrupt surrounding text;
 * they degrade cleanly to literal plain text.
 */
public final class RichTextParser {

    private static final char SECTION_SIGN = '\u00A7';

    private RichTextParser() {}

    /**
     * Parses a rich text string into an immutable list of {@link RichTextSegment}s.
     *
     * @param input raw rich text (may be null or empty)
     * @return immutable list of parsed segments
     */
    public static List<RichTextSegment> parse(String input) {
        if (input == null || input.isEmpty()) {
            return List.of();
        }
        List<RichTextSegment> segments = new ArrayList<>();
        StringBuilder plainBuf = new StringBuilder();
        TextStyle style = TextStyle.EMPTY;

        int len = input.length();
        int i = 0;
        while (i < len) {
            char c = input.charAt(i);
            if (c == SECTION_SIGN && i + 1 < len) {
                char next = input.charAt(i + 1);
                if (next == '<') {
                    int closeIdx = findClosingBracket(input, i + 2);
                    if (closeIdx > i + 2) {
                        String inner = input.substring(i + 2, closeIdx);
                        RichTextSegment directive = parseDirective(inner, style);
                        if (directive != null) {
                            flushPlain(segments, plainBuf, style);
                            segments.add(directive);
                            i = closeIdx + 1;
                            continue;
                        }
                    }
                    // Unclosed or unrecognized directive: emit literal '§' and continue safely
                    plainBuf.append(c);
                    i++;
                    continue;
                }
                if (TextStyle.isFormattingCode(next)) {
                    flushPlain(segments, plainBuf, style);
                    style = style.applyCode(next);
                    i += 2;
                    continue;
                }
            }
            plainBuf.append(c);
            i++;
        }
        flushPlain(segments, plainBuf, style);
        return List.copyOf(segments);
    }

    /**
     * Strips formatting codes and expands inline directives to readable plain text
     * suitable for search indexing and plain previews.
     *
     * @param input raw rich text (may be null)
     * @return plain text representation
     */
    public static String toPlainText(String input) {
        return toPlainText(input, UnaryOperator.identity(), UnaryOperator.identity());
    }

    /** Resolves item and key names for plain text surfaces such as table cells. */
    public static String toPlainText(
            String input, UnaryOperator<String> itemName, UnaryOperator<String> keyName) {
        List<RichTextSegment> segments = parse(input);
        if (segments.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (RichTextSegment segment : segments) {
            if (segment instanceof RichTextSegment.Plain plain) {
                sb.append(plain.text());
            } else if (segment instanceof RichTextSegment.Link link) {
                sb.append(link.label());
            } else if (segment instanceof RichTextSegment.Keybind keybind) {
                sb.append(keyName.apply(keybind.keyName()));
            } else if (segment instanceof RichTextSegment.ItemRef itemRef) {
                sb.append(itemName.apply(itemRef.itemId()));
            }
        }
        return sb.toString();
    }

    private static int findClosingBracket(String input, int start) {
        int len = input.length();
        for (int idx = start; idx < len; idx++) {
            char ch = input.charAt(idx);
            if (ch == '>') {
                return idx;
            }
            // Prevent an unclosed directive from swallowing a subsequent valid directive or newline
            if (ch == '\n' || ch == '\r' || (ch == SECTION_SIGN && idx + 1 < len && input.charAt(idx + 1) == '<')) {
                return -1;
            }
        }
        return -1;
    }

    private static RichTextSegment parseDirective(String inner, TextStyle style) {
        int firstSemi = inner.indexOf(';');
        if (firstSemi < 0) {
            return null;
        }
        String kind = inner.substring(0, firstSemi).trim().toLowerCase(Locale.ROOT);
        String rest = inner.substring(firstSemi + 1);
        return switch (kind) {
            case "link" -> {
                int secondSemi = rest.indexOf(';');
                String target;
                String label;
                if (secondSemi >= 0) {
                    target = rest.substring(0, secondSemi).trim();
                    label = rest.substring(secondSemi + 1).trim();
                } else {
                    target = rest.trim();
                    label = "";
                }
                if (target.isEmpty()) {
                    yield null;
                }
                yield new RichTextSegment.Link(target, label.isEmpty() ? target : label, style);
            }
            case "key" -> {
                String keyName = rest.trim();
                if (keyName.isEmpty()) {
                    yield null;
                }
                yield new RichTextSegment.Keybind(keyName, style);
            }
            case "item" -> {
                String itemId = rest.trim();
                if (itemId.isEmpty()) {
                    yield null;
                }
                yield new RichTextSegment.ItemRef(itemId, style);
            }
            default -> null;
        };
    }

    private static void flushPlain(List<RichTextSegment> segments, StringBuilder plainBuf, TextStyle style) {
        if (plainBuf.isEmpty()) {
            return;
        }
        String text = plainBuf.toString();
        plainBuf.setLength(0);
        if (!segments.isEmpty() && segments.get(segments.size() - 1) instanceof RichTextSegment.Plain prev
                && prev.style().equals(style)) {
            segments.set(segments.size() - 1, new RichTextSegment.Plain(prev.text() + text, style));
        } else {
            segments.add(new RichTextSegment.Plain(text, style));
        }
    }
}
