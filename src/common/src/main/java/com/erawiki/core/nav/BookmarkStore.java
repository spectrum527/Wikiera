package com.erawiki.core.nav;

import com.erawiki.core.model.WikiAnchor;
import com.erawiki.core.model.WikiBook;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Unlimited bookmark store keyed by stable logical {@link WikiAnchor}, with JSON persistence.
 *
 * <p>Because bookmarks store logical anchors ({@code namespace:entry#section}) rather than
 * page numbers or pixel coordinates, they never drift when switching languages or resizing windows.
 */
public final class BookmarkStore {

    private static final int SCHEMA_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Map<WikiAnchor, Bookmark> bookmarks = new LinkedHashMap<>();

    /** Creates an empty bookmark store. */
    public BookmarkStore() {}

    /** Adds or updates a bookmark for the given anchor. */
    public Bookmark add(WikiAnchor anchor, String customName, int color) {
        Bookmark bookmark = Bookmark.of(anchor, customName, color);
        bookmarks.put(bookmark.anchor(), bookmark);
        return bookmark;
    }

    /** Adds or updates an existing {@link Bookmark} instance. */
    public void addOrUpdate(Bookmark bookmark) {
        Objects.requireNonNull(bookmark, "bookmark must not be null");
        bookmarks.put(bookmark.anchor(), bookmark);
    }

    /**
     * Removes the bookmark for the given anchor.
     *
     * @return {@code true} if a bookmark was removed
     */
    public boolean remove(WikiAnchor anchor) {
        if (anchor == null) {
            return false;
        }
        return bookmarks.remove(anchor) != null;
    }

    /**
     * Toggles a bookmark: removes it if present, or adds it if absent.
     *
     * @return {@code true} if the bookmark is now present, {@code false} if removed
     */
    public boolean toggle(WikiAnchor anchor, String customName, int color) {
        Objects.requireNonNull(anchor, "anchor must not be null");
        if (bookmarks.containsKey(anchor)) {
            bookmarks.remove(anchor);
            return false;
        }
        add(anchor, customName, color);
        return true;
    }

    /** Returns {@code true} if the given anchor is bookmarked. */
    public boolean contains(WikiAnchor anchor) {
        return anchor != null && bookmarks.containsKey(anchor);
    }

    /** Looks up a bookmark by anchor. */
    public Optional<Bookmark> get(WikiAnchor anchor) {
        return anchor == null ? Optional.empty() : Optional.ofNullable(bookmarks.get(anchor));
    }

    /** Returns an immutable snapshot of all bookmarks in insertion order. */
    public List<Bookmark> list() {
        return List.copyOf(bookmarks.values());
    }

    /** Returns the number of stored bookmarks. */
    public int size() {
        return bookmarks.size();
    }

    /** Removes all bookmarks. */
    public void clear() {
        bookmarks.clear();
    }

    /** Serializes this store to a human-readable JSON string. */
    public String toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("version", SCHEMA_VERSION);
        JsonArray arr = new JsonArray();
        for (Bookmark b : bookmarks.values()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("anchor", b.anchor().toAnchorString());
            if (!b.customName().isEmpty()) {
                obj.addProperty("name", b.customName());
            }
            obj.addProperty("color", String.format("#%06X", b.color() & 0xFFFFFF));
            obj.addProperty("created_at", b.createdAt());
            arr.add(obj);
        }
        root.add("bookmarks", arr);
        return GSON.toJson(root);
    }

    /**
     * Parses a {@link BookmarkStore} from JSON. Malformed individual entries are skipped safely.
     *
     * @param json JSON string (if null or blank, returns an empty store)
     * @return populated {@link BookmarkStore}
     */
    public static BookmarkStore fromJson(String json) {
        BookmarkStore store = new BookmarkStore();
        if (json == null || json.isBlank()) {
            return store;
        }
        JsonElement parsed;
        try {
            parsed = JsonParser.parseString(json);
        } catch (JsonSyntaxException e) {
            return store;
        }
        if (!parsed.isJsonObject()) {
            return store;
        }
        JsonArray arr = parsed.getAsJsonObject().getAsJsonArray("bookmarks");
        if (arr == null) {
            return store;
        }
        for (JsonElement elem : arr) {
            if (!elem.isJsonObject()) {
                continue;
            }
            JsonObject obj = elem.getAsJsonObject();
            String anchorStr = obj.has("anchor") && obj.get("anchor").isJsonPrimitive()
                    ? obj.get("anchor").getAsString()
                    : null;
            Optional<WikiAnchor> anchor = WikiAnchor.tryParse(anchorStr);
            if (anchor.isEmpty()) {
                continue;
            }
            String name = obj.has("name") && obj.get("name").isJsonPrimitive()
                    ? obj.get("name").getAsString()
                    : "";
            int color = Bookmark.DEFAULT_COLOR;
            if (obj.has("color") && obj.get("color").isJsonPrimitive()) {
                JsonElement colorElem = obj.get("color");
                if (colorElem.getAsJsonPrimitive().isNumber()) {
                    color = colorElem.getAsInt() & 0xFFFFFF;
                } else {
                    color = WikiBook.parseHexColor(colorElem.getAsString(), Bookmark.DEFAULT_COLOR);
                }
            }
            long createdAt = obj.has("created_at") && obj.get("created_at").isJsonPrimitive()
                    ? obj.get("created_at").getAsLong()
                    : 0L;
            store.addOrUpdate(new Bookmark(anchor.get(), name, color, createdAt));
        }
        return store;
    }

    /** Saves all bookmarks to a UTF-8 JSON file, creating parent directories if needed. */
    public void saveToFile(Path path) throws IOException {
        Objects.requireNonNull(path, "path must not be null");
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(path, toJson(), StandardCharsets.UTF_8);
    }

    /**
     * Loads bookmarks from a UTF-8 JSON file. Returns an empty store if the file does not exist.
     */
    public static BookmarkStore loadFromFile(Path path) throws IOException {
        Objects.requireNonNull(path, "path must not be null");
        if (!Files.exists(path)) {
            return new BookmarkStore();
        }
        String content = Files.readString(path, StandardCharsets.UTF_8);
        return fromJson(content);
    }

    /** Returns bookmarks filtered to a specific namespace. */
    public List<Bookmark> listForNamespace(String namespace) {
        if (namespace == null || namespace.isBlank()) {
            return List.of();
        }
        String target = namespace.trim().toLowerCase(java.util.Locale.ROOT);
        List<Bookmark> result = new ArrayList<>();
        for (Bookmark b : bookmarks.values()) {
            if (b.anchor().namespace().equals(target)) {
                result.add(b);
            }
        }
        return List.copyOf(result);
    }
}
