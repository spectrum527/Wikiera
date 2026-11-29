package com.erawiki.core.loader;

import java.util.Locale;
import java.util.Objects;

/**
 * Platform-independent representation of a raw JSON resource discovered under
 * {@code assets/<namespace>/era_wiki/<relativePath>}.
 *
 * @param namespace resource namespace (lowercase, non-blank)
 * @param relativePath normalized slash-separated path relative to {@code era_wiki/}
 *     (e.g. {@code book.json}, {@code categories/power.json}, {@code entries/zh_cn/generators.json})
 * @param content UTF-8 JSON content
 */
public record WikiResource(String namespace, String relativePath, String content) {

    public WikiResource {
        Objects.requireNonNull(namespace, "namespace must not be null");
        Objects.requireNonNull(relativePath, "relativePath must not be null");
        Objects.requireNonNull(content, "content must not be null");
        namespace = namespace.trim().toLowerCase(Locale.ROOT);
        if (namespace.isEmpty()) {
            throw new IllegalArgumentException("namespace must not be blank");
        }
        String normalized = relativePath.trim().replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (normalized.startsWith("era_wiki/")) {
            normalized = normalized.substring("era_wiki/".length());
        }
        relativePath = normalized;
    }
}
