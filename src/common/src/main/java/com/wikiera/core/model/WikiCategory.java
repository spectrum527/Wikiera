package com.wikiera.core.model;

import java.util.Locale;
import java.util.Objects;

/**
 * Category node definition ({@code assets/<namespace>/era_wiki/categories/<id>.json}).
 *
 * <p>Categories support arbitrary nesting via {@link #parent} referencing another category ID
 * within the same namespace.
 *
 * @param namespace owning book namespace (lowercase)
 * @param id category identifier within the namespace (lowercase)
 * @param parent optional parent category ID within the same namespace (empty string for top-level)
 * @param order sort order among sibling categories (lower appears first)
 * @param icon item ID used as the category icon
 * @param title localized category title
 */
public record WikiCategory(
        String namespace,
        String id,
        String parent,
        int order,
        String icon,
        LocalizedText title) {

    public WikiCategory {
        Objects.requireNonNull(namespace, "namespace must not be null");
        Objects.requireNonNull(id, "id must not be null");
        namespace = namespace.trim().toLowerCase(Locale.ROOT);
        id = id.trim().toLowerCase(Locale.ROOT);
        if (namespace.isEmpty() || id.isEmpty()) {
            throw new IllegalArgumentException("namespace and id must not be blank");
        }
        parent = parent == null ? "" : parent.trim().toLowerCase(Locale.ROOT);
        if (parent.equals(id)) {
            parent = "";
        }
        icon = icon == null ? "" : icon.trim();
        title = title == null ? LocalizedText.EMPTY : title;
    }

    /** Returns {@code true} if this category has no parent. */
    public boolean isRoot() {
        return parent.isEmpty();
    }

    /** Returns the fully-qualified category key {@code <namespace>:<id>}. */
    public String fullId() {
        return namespace + ":" + id;
    }

    /** Resolves the category title for the given language, falling back to {@link #id}. */
    public String resolveTitle(String language) {
        String resolved = title.resolve(language);
        return resolved.isEmpty() ? id : resolved;
    }
}
