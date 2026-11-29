package com.erawiki.core.model;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * A localized wiki article ({@code assets/<namespace>/era_wiki/entries/<lang>/<id>.json}).
 *
 * @param namespace owning book namespace (lowercase)
 * @param id entry identifier within the namespace (lowercase)
 * @param language language code this entry was loaded from (e.g. {@code zh_cn} or {@code en_us})
 * @param category category ID within the same namespace (empty if uncategorized)
 * @param order sort order within the category (lower appears first)
 * @param title localized entry title
 * @param summary brief summary shown in search results and previews
 * @param icon item ID used as the entry icon
 * @param tags searchable keywords and aliases
 * @param itemBindings item/block IDs that resolve to this entry on sneak-right-click or item click
 * @param sections ordered list of logical sections
 */
public record WikiEntry(
        String namespace,
        String id,
        String language,
        String category,
        int order,
        String title,
        String summary,
        String icon,
        List<String> tags,
        List<String> itemBindings,
        List<WikiSection> sections) {

    public WikiEntry {
        Objects.requireNonNull(namespace, "namespace must not be null");
        Objects.requireNonNull(id, "id must not be null");
        namespace = namespace.trim().toLowerCase(Locale.ROOT);
        id = id.trim().toLowerCase(Locale.ROOT);
        if (namespace.isEmpty() || id.isEmpty()) {
            throw new IllegalArgumentException("namespace and id must not be blank");
        }
        language = language == null ? "en_us" : language.trim().toLowerCase(Locale.ROOT);
        category = category == null ? "" : category.trim().toLowerCase(Locale.ROOT);
        title = title == null || title.isEmpty() ? id : title;
        summary = summary == null ? "" : summary;
        icon = icon == null ? "" : icon.trim();
        tags = tags == null ? List.of() : List.copyOf(tags);
        itemBindings = itemBindings == null ? List.of() : List.copyOf(itemBindings);
        sections = sections == null ? List.of() : List.copyOf(sections);
    }

    /** Returns the root logical anchor {@code <namespace>:<id>} for this entry. */
    public WikiAnchor anchor() {
        return WikiAnchor.of(namespace, id);
    }

    /** Returns a logical anchor pointing to a specific section of this entry. */
    public WikiAnchor sectionAnchor(String sectionId) {
        return WikiAnchor.of(namespace, id, sectionId);
    }

    /** Looks up a section by its ID (case-insensitive). */
    public Optional<WikiSection> findSection(String sectionId) {
        if (sectionId == null || sectionId.isBlank()) {
            return Optional.empty();
        }
        String target = sectionId.trim().toLowerCase(Locale.ROOT);
        for (WikiSection section : sections) {
            if (section.id().equals(target)) {
                return Optional.of(section);
            }
        }
        return Optional.empty();
    }
}
