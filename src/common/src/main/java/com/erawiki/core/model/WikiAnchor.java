package com.erawiki.core.model;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Stable logical anchor identifying a wiki entry or a specific section within an entry.
 *
 * <p>Canonical format: {@code <namespace>:<entry_id>} or {@code <namespace>:<entry_id>#<section_id>}.
 * Anchors never couple to page numbers or pixel coordinates, remaining stable across language switches.
 *
 * @param namespace mod or resource namespace (lowercase, non-blank)
 * @param entryId entry identifier within the namespace (lowercase, non-blank)
 * @param sectionId optional section identifier (empty string if targeting the entry root)
 */
public record WikiAnchor(String namespace, String entryId, String sectionId) {

    public WikiAnchor {
        namespace = normalizeRequired(namespace, "namespace");
        entryId = normalizeRequired(entryId, "entryId");
        sectionId = sectionId == null ? "" : sectionId.trim().toLowerCase(Locale.ROOT);
    }

    /** Creates an anchor targeting the root of an entry (no section). */
    public static WikiAnchor of(String namespace, String entryId) {
        return new WikiAnchor(namespace, entryId, "");
    }

    /** Creates an anchor targeting a specific section of an entry. */
    public static WikiAnchor of(String namespace, String entryId, String sectionId) {
        return new WikiAnchor(namespace, entryId, sectionId);
    }

    /**
     * Parses a canonical anchor string such as {@code mhera:generators#overview} or {@code mhera:generators}.
     *
     * @param raw the raw anchor string
     * @return the parsed anchor
     * @throws IllegalArgumentException if the string is missing a namespace or entry ID
     */
    public static WikiAnchor parse(String raw) {
        return parse(raw, null);
    }

    /**
     * Parses an anchor string, using {@code defaultNamespace} when no colon prefix is present.
     *
     * @param raw the raw anchor string
     * @param defaultNamespace fallback namespace if {@code raw} omits {@code namespace:}, may be null
     * @return the parsed anchor
     * @throws IllegalArgumentException if the string cannot be parsed into a valid anchor
     */
    public static WikiAnchor parse(String raw, String defaultNamespace) {
        return tryParse(raw, defaultNamespace)
                .orElseThrow(() -> new IllegalArgumentException("Invalid wiki anchor: '" + raw + "'"));
    }

    /** Attempts to parse a canonical anchor string without throwing. */
    public static Optional<WikiAnchor> tryParse(String raw) {
        return tryParse(raw, null);
    }

    /** Attempts to parse an anchor string with an optional default namespace without throwing. */
    public static Optional<WikiAnchor> tryParse(String raw, String defaultNamespace) {
        if (raw == null) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        String entryPart = trimmed;
        String sectionPart = "";
        int hashIdx = trimmed.indexOf('#');
        if (hashIdx >= 0) {
            entryPart = trimmed.substring(0, hashIdx).trim();
            sectionPart = trimmed.substring(hashIdx + 1).trim();
        }
        String ns;
        String entry;
        int colonIdx = entryPart.indexOf(':');
        if (colonIdx >= 0) {
            ns = entryPart.substring(0, colonIdx).trim();
            entry = entryPart.substring(colonIdx + 1).trim();
        } else {
            if (defaultNamespace == null || defaultNamespace.trim().isEmpty()) {
                return Optional.empty();
            }
            ns = defaultNamespace.trim();
            entry = entryPart;
        }
        if (ns.isEmpty() || entry.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new WikiAnchor(ns, entry, sectionPart));
    }

    /** Returns {@code true} if this anchor points to a specific section. */
    public boolean hasSection() {
        return !sectionId.isEmpty();
    }

    /** Returns the entry key {@code <namespace>:<entry_id>} without any section suffix. */
    public String entryKey() {
        return namespace + ":" + entryId;
    }

    /** Returns a copy of this anchor without a section suffix. */
    public WikiAnchor withoutSection() {
        return sectionId.isEmpty() ? this : new WikiAnchor(namespace, entryId, "");
    }

    /** Returns a copy of this anchor targeting the given section. */
    public WikiAnchor withSection(String newSectionId) {
        return new WikiAnchor(namespace, entryId, newSectionId);
    }

    /** Formats this anchor in canonical string form. */
    public String toAnchorString() {
        return sectionId.isEmpty() ? entryKey() : entryKey() + "#" + sectionId;
    }

    @Override
    public String toString() {
        return toAnchorString();
    }

    private static String normalizeRequired(String value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " must not be null");
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return normalized;
    }
}
