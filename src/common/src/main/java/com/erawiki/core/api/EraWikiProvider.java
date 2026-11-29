package com.erawiki.core.api;

import com.erawiki.core.model.WikiBook;
import com.erawiki.core.model.WikiCategory;
import com.erawiki.core.model.WikiEntry;

/**
 * Optional Java SPI discovered via {@link java.util.ServiceLoader} that allows external mods
 * to dynamically register or override wiki books, categories, and entries without hard compile-time
 * coupling to EraWiki internals.
 *
 * <p>Register implementations in
 * {@code META-INF/services/com.erawiki.core.api.EraWikiProvider}.
 */
public interface EraWikiProvider {

    /**
     * Provider priority controlling merge order. Higher priority providers are applied after
     * lower priority providers and may override books, categories, or entries with the same ID.
     *
     * <p>Resource-pack JSON definitions are loaded first at baseline priority {@code 0};
     * Java SPI providers run afterwards in ascending {@code priority()} order.
     *
     * @return provider merge priority (default {@code 0})
     */
    default int priority() {
        return 0;
    }

    /**
     * Contributes books, categories, and localized entries into the wiki repository.
     *
     * @param builder mutable collector receiving provider contributions
     */
    void register(WikiBuilder builder);

    /** Collector passed to {@link EraWikiProvider#register(WikiBuilder)}. */
    interface WikiBuilder {

        /** Registers or replaces a {@link WikiBook} by its {@link WikiBook#id()}. */
        WikiBuilder addBook(WikiBook book);

        /** Registers or replaces a {@link WikiCategory} by its {@code (namespace, id)}. */
        WikiBuilder addCategory(WikiCategory category);

        /**
         * Registers or replaces a localized {@link WikiEntry} under {@link WikiEntry#language()}.
         *
         * @param entry localized wiki entry
         * @return this builder for chaining
         */
        WikiBuilder addEntry(WikiEntry entry);
    }
}
