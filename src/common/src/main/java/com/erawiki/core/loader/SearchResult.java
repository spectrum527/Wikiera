package com.erawiki.core.loader;

import com.erawiki.core.model.WikiAnchor;
import com.erawiki.core.model.WikiEntry;
import java.util.Objects;

/**
 * Ranked search hit produced by {@link WikiSearchIndex}.
 *
 * @param anchor best matching logical anchor (points to a section if a section/block matched best)
 * @param entry matched wiki entry
 * @param matchedSectionTitle title of the matched section, or empty string for entry-level matches
 * @param snippet brief plain-text excerpt around the match
 * @param score relevance score (higher is more relevant)
 */
public record SearchResult(
        WikiAnchor anchor,
        WikiEntry entry,
        String matchedSectionTitle,
        String snippet,
        int score) {

    public SearchResult {
        Objects.requireNonNull(anchor, "anchor must not be null");
        Objects.requireNonNull(entry, "entry must not be null");
        matchedSectionTitle = matchedSectionTitle == null ? "" : matchedSectionTitle;
        snippet = snippet == null ? "" : snippet;
    }
}
