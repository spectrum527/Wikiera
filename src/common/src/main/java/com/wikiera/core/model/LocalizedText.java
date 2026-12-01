package com.wikiera.core.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Immutable multilingual text map with deterministic fallback resolution.
 *
 * <p>Resolution order: requested language &rarr; {@code en_us} &rarr; {@code zh_cn} &rarr; first available entry.
 *
 * @param translations immutable map of lowercase language code to localized text
 */
public record LocalizedText(Map<String, String> translations) {

    /** Empty localized text instance. */
    public static final LocalizedText EMPTY = new LocalizedText(Map.of());

    public LocalizedText {
        if (translations == null || translations.isEmpty()) {
            translations = Map.of();
        } else {
            Map<String, String> copy = new LinkedHashMap<>();
            for (Map.Entry<String, String> e : translations.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    String key = e.getKey().trim().toLowerCase(Locale.ROOT);
                    if (!key.isEmpty()) {
                        copy.put(key, e.getValue());
                    }
                }
            }
            translations = Collections.unmodifiableMap(copy);
        }
    }

    /** Creates a {@link LocalizedText} from an arbitrary map. */
    public static LocalizedText of(Map<String, String> translations) {
        return new LocalizedText(translations);
    }

    /** Creates a {@link LocalizedText} containing Simplified Chinese and US English variants. */
    public static LocalizedText of(String zhCn, String enUs) {
        Map<String, String> map = new LinkedHashMap<>();
        if (zhCn != null) {
            map.put("zh_cn", zhCn);
        }
        if (enUs != null) {
            map.put("en_us", enUs);
        }
        return new LocalizedText(map);
    }

    /** Creates a {@link LocalizedText} with a single default ({@code en_us}) text value. */
    public static LocalizedText ofSingle(String text) {
        if (text == null || text.isEmpty()) {
            return EMPTY;
        }
        return new LocalizedText(Map.of("en_us", text));
    }

    /**
     * Resolves the best matching translation for the requested language code.
     *
     * @param language Minecraft language code such as {@code zh_cn} or {@code en_us}
     * @return the resolved string, or empty string if no translations exist
     */
    public String resolve(String language) {
        if (translations.isEmpty()) {
            return "";
        }
        if (language != null) {
            String normalized = language.trim().toLowerCase(Locale.ROOT);
            String exact = translations.get(normalized);
            if (exact != null) {
                return exact;
            }
        }
        String enUs = translations.get("en_us");
        if (enUs != null) {
            return enUs;
        }
        String zhCn = translations.get("zh_cn");
        if (zhCn != null) {
            return zhCn;
        }
        return translations.values().iterator().next();
    }

    /** Returns {@code true} if no translations are present. */
    public boolean isEmpty() {
        return translations.isEmpty();
    }
}
