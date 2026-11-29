package com.erawiki.core.loader;

import com.erawiki.core.model.WikiCategory;
import com.erawiki.core.model.WikiEntry;
import java.util.List;
import java.util.Objects;

/**
 * Immutable tree node representing a category together with its ordered subcategories and entries.
 *
 * @param category the category metadata
 * @param children ordered child category nodes
 * @param entries ordered entries directly belonging to this category
 */
public record CategoryNode(WikiCategory category, List<CategoryNode> children, List<WikiEntry> entries) {

    public CategoryNode {
        Objects.requireNonNull(category, "category must not be null");
        children = children == null ? List.of() : List.copyOf(children);
        entries = entries == null ? List.of() : List.copyOf(entries);
    }

    /** Returns {@code true} if this node and all its descendants contain no entries. */
    public boolean isEmptyRecursive() {
        if (!entries.isEmpty()) {
            return false;
        }
        for (CategoryNode child : children) {
            if (!child.isEmptyRecursive()) {
                return false;
            }
        }
        return true;
    }
}
