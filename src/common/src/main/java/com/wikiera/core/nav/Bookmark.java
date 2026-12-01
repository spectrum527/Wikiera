package com.wikiera.core.nav;

import com.wikiera.core.model.WikiAnchor;
import java.util.Objects;

/**
 * User bookmark bound to a stable logical {@link WikiAnchor}.
 *
 * @param anchor logical anchor ({@code namespace:entry} or {@code namespace:entry#section})
 * @param customName optional user-chosen label (empty string uses localized entry/section title)
 * @param color 24-bit RGB tag color (defaults to amber {@code 0xF59E0B})
 * @param createdAt epoch milliseconds when the bookmark was created
 */
public record Bookmark(WikiAnchor anchor, String customName, int color, long createdAt) {

    /** Default bookmark accent color (amber gold). */
    public static final int DEFAULT_COLOR = 0xF59E0B;

    public Bookmark {
        Objects.requireNonNull(anchor, "anchor must not be null");
        customName = customName == null ? "" : customName.trim();
        color = color & 0xFFFFFF;
    }

    /** Creates a bookmark with current system timestamp. */
    public static Bookmark of(WikiAnchor anchor, String customName, int color) {
        return new Bookmark(anchor, customName, color, System.currentTimeMillis());
    }

    /** Creates a bookmark with default color and no custom name. */
    public static Bookmark of(WikiAnchor anchor) {
        return of(anchor, "", DEFAULT_COLOR);
    }
}
