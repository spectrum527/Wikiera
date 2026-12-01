package com.wikiera.core.model;

import java.util.Locale;
import java.util.Objects;

/**
 * Metadata for a mod's wiki book tab ({@code assets/<namespace>/era_wiki/book.json}).
 *
 * @param id book / namespace identifier (lowercase, non-blank)
 * @param requiredMod optional mod ID that must be loaded for this book to appear (empty if always visible)
 * @param order sort order among top-level books (lower appears first; default 100)
 * @param icon item ID used as the tab icon (e.g. {@code mhera:wrench})
 * @param accentColor hex accent color string (e.g. {@code #38BDF8})
 * @param title localized book title
 * @param subtitle localized book subtitle / description
 * @param landingEntry optional default landing anchor when opening this book
 */
public record WikiBook(
        String id,
        String requiredMod,
        int order,
        String icon,
        String accentColor,
        LocalizedText title,
        LocalizedText subtitle,
        WikiAnchor landingEntry) {

    /** Default accent color (blueprint cyan) when omitted or invalid. */
    public static final String DEFAULT_ACCENT_COLOR = "#38BDF8";

    /** Default RGB value for {@link #DEFAULT_ACCENT_COLOR}. */
    public static final int DEFAULT_ACCENT_RGB = 0x38BDF8;

    public WikiBook {
        Objects.requireNonNull(id, "id must not be null");
        id = id.trim().toLowerCase(Locale.ROOT);
        if (id.isEmpty()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        requiredMod = requiredMod == null ? "" : requiredMod.trim().toLowerCase(Locale.ROOT);
        icon = icon == null ? "" : icon.trim();
        accentColor = (accentColor == null || accentColor.trim().isEmpty())
                ? DEFAULT_ACCENT_COLOR
                : accentColor.trim();
        title = title == null ? LocalizedText.EMPTY : title;
        subtitle = subtitle == null ? LocalizedText.EMPTY : subtitle;
    }

    /** Resolves the book title for the given language, falling back to {@link #id}. */
    public String resolveTitle(String language) {
        String resolved = title.resolve(language);
        return resolved.isEmpty() ? id : resolved;
    }

    /** Resolves the book subtitle for the given language. */
    public String resolveSubtitle(String language) {
        return subtitle.resolve(language);
    }

    /** Parses {@link #accentColor} into a 24-bit RGB integer, falling back to {@link #DEFAULT_ACCENT_RGB}. */
    public int accentRgb() {
        return parseHexColor(accentColor, DEFAULT_ACCENT_RGB);
    }

    /** Parses a {@code #RRGGBB} or {@code RRGGBB} hex string into an RGB int. */
    public static int parseHexColor(String hex, int fallback) {
        if (hex == null) {
            return fallback;
        }
        String s = hex.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        } else if (s.startsWith("0x") || s.startsWith("0X")) {
            s = s.substring(2);
        }
        if (s.length() == 6) {
            try {
                return Integer.parseInt(s, 16) & 0xFFFFFF;
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}
