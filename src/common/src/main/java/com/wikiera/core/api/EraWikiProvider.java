package com.wikiera.core.api;

import com.wikiera.core.model.WikiBook;
import com.wikiera.core.model.WikiCategory;
import com.wikiera.core.model.WikiEntry;

/**
 * Optional Java SPI discovered via {@link java.util.ServiceLoader} that allows external mods
 * to dynamically register or override wiki books, categories, and entries without hard compile-time
 * coupling to Wikiera internals.
 *
 * <p>Register implementations in
 * {@code META-INF/services/com.wikiera.core.api.EraWikiProvider}.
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
     * Version of the client-side data used by this provider. Dynamic providers should return
     * a cheap, stable value that changes after a successful catalog sync. Static books use zero.
     */
    default long contentRevision() {
        return 0L;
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
