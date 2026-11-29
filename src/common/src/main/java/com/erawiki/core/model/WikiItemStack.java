package com.erawiki.core.model;

/**
 * Platform-independent item stack descriptor used in machine recipes and item showcases.
 *
 * @param item item registry ID (e.g. {@code minecraft:raw_iron} or {@code mhera:crushed_iron_ore})
 * @param count stack count (at least 1)
 * @param label optional display label override (empty if default item name should be used)
 * @param target optional wiki anchor target string for click navigation (empty if none)
 */
public record WikiItemStack(String item, int count, String label, String target) {

    public WikiItemStack {
        item = item == null ? "" : item.trim();
        count = Math.max(1, count);
        label = label == null ? "" : label;
        target = target == null ? "" : target.trim();
    }

    /** Creates an item stack with item ID and count (no label or target override). */
    public static WikiItemStack of(String item, int count) {
        return new WikiItemStack(item, count, "", "");
    }

    /** Creates a single-count item stack. */
    public static WikiItemStack of(String item) {
        return new WikiItemStack(item, 1, "", "");
    }
}
