package com.wikiera.core.nav;

import com.wikiera.core.model.WikiAnchor;
import java.util.Objects;

/**
 * Immutable navigation state pairing a logical {@link WikiAnchor} with its vertical scroll offset.
 *
 * @param anchor logical wiki anchor (never null)
 * @param scrollOffset non-negative scroll offset in logical pixels
 */
public record HistoryEntry(WikiAnchor anchor, double scrollOffset) {

    public HistoryEntry {
        Objects.requireNonNull(anchor, "anchor must not be null");
        scrollOffset = Math.max(0.0, scrollOffset);
    }

    /** Creates an entry at scroll offset {@code 0.0}. */
    public static HistoryEntry of(WikiAnchor anchor) {
        return new HistoryEntry(anchor, 0.0);
    }

    /** Returns a copy with an updated scroll offset. */
    public HistoryEntry withScroll(double newScrollOffset) {
        return new HistoryEntry(anchor, newScrollOffset);
    }
}
