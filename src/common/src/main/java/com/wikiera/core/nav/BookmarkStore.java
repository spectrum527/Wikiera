package com.wikiera.core.nav;

import com.wikiera.core.model.WikiAnchor;
import com.wikiera.core.model.WikiBook;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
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

    private boolean recovered;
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
        if (json == null || json.isBlank()) return store;
        JsonElement parsed;
        try {
            parsed = JsonParser.parseString(json);
        } catch (JsonSyntaxException e) {
            store.recovered = true;
            return store;
        }
        JsonElement values = parsed.isJsonObject() ? parsed.getAsJsonObject().get("bookmarks") : null;
        if (values == null || !values.isJsonArray()) {
            store.recovered = true;
            return store;
        }
        for (JsonElement elem : values.getAsJsonArray()) {
            if (!elem.isJsonObject()) {
                store.recovered = true;
                continue;
            }
            JsonObject obj = elem.getAsJsonObject();
            Optional<WikiAnchor> anchor = WikiAnchor.tryParse(store.text(obj, "anchor"));
            if (anchor.isEmpty()) {
                store.recovered = true;
                continue;
            }
            int color = Bookmark.DEFAULT_COLOR;
            if (obj.has("color")) {
                JsonElement value = obj.get("color");
                if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                    color = (int) store.number(value, Bookmark.DEFAULT_COLOR) & 0xFFFFFF;
                } else {
                    color = WikiBook.parseHexColor(store.text(obj, "color"), -1);
                    if (color < 0) {
                        color = Bookmark.DEFAULT_COLOR;
                        store.recovered = true;
                    }
                }
            }
            long createdAt = obj.has("created_at") ? store.number(obj.get("created_at"), 0L) : 0L;
            store.addOrUpdate(new Bookmark(anchor.get(), store.text(obj, "name"), color, createdAt));
        }
        return store;
    }

    private String text(JsonObject obj, String key) {
        JsonElement value = obj.get(key);
        if (value == null) return "";
        if (value.isJsonPrimitive()) return value.getAsString();
        recovered = true;
        return "";
    }

    private long number(JsonElement value, long fallback) {
        if (value.isJsonPrimitive()) {
            try {
                return Long.parseLong(value.getAsString());
            } catch (NumberFormatException ignored) {
                // A damaged optional field should not discard its bookmark.
            }
        }
        recovered = true;
        return fallback;
    }

    /** Saves all bookmarks to a UTF-8 JSON file, creating parent directories if needed. */
    public void saveToFile(Path path) throws IOException {
        Objects.requireNonNull(path, "path must not be null");
        Path parent = path.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        if (recovered && Files.exists(path)) {
            Path backup = Files.createTempFile(parent, path.getFileName() + ".damaged-", ".bak");
            Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
            System.getLogger(BookmarkStore.class.getName()).log(
                    System.Logger.Level.WARNING, "Backed up damaged bookmarks to {0}", backup);
        }
        Path tmp = Files.createTempFile(parent, "wikiera-bookmarks-", ".tmp");
        try {
            Files.writeString(tmp, toJson(), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
            recovered = false;
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /**
     * Loads bookmarks from a UTF-8 JSON file. Returns an empty store if the file does not exist.
     */
    public static BookmarkStore loadFromFile(Path path) throws IOException {
        Objects.requireNonNull(path, "path must not be null");
        if (Files.notExists(path)) {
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
