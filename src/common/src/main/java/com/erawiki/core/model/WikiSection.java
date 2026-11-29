package com.erawiki.core.model;

import java.util.List;
import java.util.Locale;

/**
 * Logical section within a {@link WikiEntry}, addressable by {@code <namespace>:<entry>#<section>}.
 *
 * @param id section identifier (lowercase)
 * @param title localized display title of the section
 * @param blocks ordered list of content blocks in this section
 */
public record WikiSection(String id, String title, List<WikiBlock> blocks) {

    public WikiSection {
        id = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        title = title == null ? "" : title;
        blocks = blocks == null ? List.of() : List.copyOf(blocks);
    }
}
