package com.wikiera.core.loader;

import com.wikiera.core.model.LocalizedText;
import com.wikiera.core.model.WikiAnchor;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiBook;
import com.wikiera.core.model.WikiCategory;
import com.wikiera.core.model.WikiEntry;
import com.wikiera.core.model.WikiItemStack;
import com.wikiera.core.model.WikiSection;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java Gson parser for Wikiera JSON protocol files ({@code book.json},
 * {@code categories/*.json}, and {@code entries/<lang>/*.json}).
 */
public final class WikiJsonLoader {

    private static final int DEFAULT_ORDER = 100;

    private WikiJsonLoader() {}

    /**
     * Parses a {@code book.json} document into a {@link WikiBook}.
     *
     * @param namespace resource namespace
     * @param json raw JSON string
     * @return parsed {@link WikiBook}
     */
    public static WikiBook parseBook(String namespace, String json) {
        JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
        String id = getString(obj, "id", namespace);
        if (!id.isBlank() && !namespace.equalsIgnoreCase(id.trim())) {
            System.getLogger(WikiJsonLoader.class.getName()).log(System.Logger.Level.WARNING,
                    "Ignoring mismatched book ID {0} in assets/{1}/era_wiki/book.json. Using namespace {1}.",
                    id, namespace);
        }
        id = namespace;
        String requiredMod = getString(obj, "required_mod", "");
        int order = getInt(obj, "order", DEFAULT_ORDER);
        String icon = getString(obj, "icon", "");
        String accentColor = getString(obj, "accent_color", WikiBook.DEFAULT_ACCENT_COLOR);
        LocalizedText title = parseLocalizedText(obj.get("title"));
        LocalizedText subtitle = parseLocalizedText(obj.get("subtitle"));
        String landingRaw = getString(obj, "landing_entry", "");
        WikiAnchor landing = WikiAnchor.tryParse(landingRaw, id).orElse(null);
        return new WikiBook(id, requiredMod, order, icon, accentColor, title, subtitle, landing);
    }

    /**
     * Parses a {@code categories/<id>.json} document into a {@link WikiCategory}.
     *
     * @param namespace owning book namespace
     * @param fallbackId filename-derived category ID used if JSON omits {@code id}
     * @param json raw JSON string
     * @return parsed {@link WikiCategory}
     */
    public static WikiCategory parseCategory(String namespace, String fallbackId, String json) {
        JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
        String id = getString(obj, "id", fallbackId);
        if (id.isBlank()) {
            id = fallbackId;
        }
        String parent = getString(obj, "parent", "");
        int order = getInt(obj, "order", DEFAULT_ORDER);
        String icon = getString(obj, "icon", "");
        LocalizedText title = parseLocalizedText(obj.get("title"));
        return new WikiCategory(namespace, id, parent, order, icon, title);
    }

    /**
     * Parses an {@code entries/<lang>/<id>.json} document into a {@link WikiEntry}.
     *
     * @param namespace owning book namespace
     * @param language language code (e.g. {@code zh_cn} or {@code en_us})
     * @param fallbackId filename-derived entry ID used if JSON omits {@code id}
     * @param json raw JSON string
     * @return parsed {@link WikiEntry}
     */
    public static WikiEntry parseEntry(String namespace, String language, String fallbackId, String json) {
        JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
        String id = getString(obj, "id", fallbackId);
        if (id.isBlank()) {
            id = fallbackId;
        }
        String category = getString(obj, "category", "");
        int order = getInt(obj, "order", DEFAULT_ORDER);
        String title = getString(obj, "title", id);
        String summary = getString(obj, "summary", "");
        String icon = getString(obj, "icon", "");
        List<String> tags = parseStringList(obj.get("tags"));
        List<String> itemBindings = parseStringList(obj.get("item_bindings"));

        List<WikiSection> sections = new ArrayList<>();
        if (obj.has("sections") && obj.get("sections").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("sections");
            int idx = 0;
            for (JsonElement elem : arr) {
                if (elem.isJsonObject()) {
                    sections.add(parseSection(elem.getAsJsonObject(), "section_" + idx));
                    idx++;
                }
            }
        }
        return new WikiEntry(
                namespace, id, language, category, order, title, summary, icon, tags, itemBindings, sections);
    }

    /** Parses a single {@link WikiSection} object. */
    public static WikiSection parseSection(JsonObject obj, String fallbackId) {
        String id = getString(obj, "id", fallbackId);
        if (id.isBlank()) {
            id = fallbackId;
        }
        String title = getString(obj, "title", "");
        List<WikiBlock> blocks = new ArrayList<>();
        if (obj.has("blocks") && obj.get("blocks").isJsonArray()) {
            for (JsonElement elem : obj.getAsJsonArray("blocks")) {
                if (elem.isJsonObject()) {
                    WikiBlock block = parseBlock(elem.getAsJsonObject());
                    if (block != null) {
                        blocks.add(block);
                    }
                }
            }
        }
        return new WikiSection(id, title, blocks);
    }

    /**
     * Parses a single {@link WikiBlock} JSON object supporting all 11 contract block types.
     *
     * @param obj JSON object with a {@code type} field
     * @return parsed {@link WikiBlock}, or {@code null} if the object has an unsupported unknown type with no text
     */
    public static WikiBlock parseBlock(JsonObject obj) {
        String type = getString(obj, "type", "").trim().toLowerCase(Locale.ROOT);
        return switch (type) {
            case "heading" -> new WikiBlock.Heading(getInt(obj, "level", 2), getString(obj, "text", ""));
            case "paragraph" -> new WikiBlock.Paragraph(getString(obj, "text", ""));
            case "bullets" -> new WikiBlock.Bullets(parseStringList(obj.get("items")));
            case "callout" -> new WikiBlock.Callout(
                    WikiBlock.CalloutStyle.fromString(getString(obj, "style", "info")),
                    getString(obj, "title", ""),
                    getString(obj, "text", ""));
            case "table" -> parseTable(obj);
            case "item_showcase" -> parseItemShowcase(obj);
            case "recipe" -> new WikiBlock.Recipe(getString(obj, "item", ""), getString(obj, "title", ""));
            case "machine_recipe" -> parseMachineRecipe(obj);
            case "code" -> new WikiBlock.Code(
                    getString(obj, "language", ""),
                    getString(obj, "title", ""),
                    parseStringList(obj.get("lines")));
            case "image" -> new WikiBlock.Image(
                    getString(obj, "texture", ""),
                    getInt(obj, "width", 200),
                    getInt(obj, "height", 80),
                    getString(obj, "caption", ""));
            case "divider" -> WikiBlock.Divider.INSTANCE;
            default -> {
                String fallbackText = getString(obj, "text", "");
                yield fallbackText.isEmpty() ? null : new WikiBlock.Paragraph(fallbackText);
            }
        };
    }

    private static WikiBlock.Table parseTable(JsonObject obj) {
        List<String> headers = parseStringList(obj.get("headers"));
        List<List<String>> rows = new ArrayList<>();
        if (obj.has("rows") && obj.get("rows").isJsonArray()) {
            for (JsonElement rowElem : obj.getAsJsonArray("rows")) {
                if (rowElem.isJsonArray()) {
                    rows.add(parseStringList(rowElem));
                }
            }
        }
        return new WikiBlock.Table(headers, rows);
    }

    private static WikiBlock.ItemShowcase parseItemShowcase(JsonObject obj) {
        String title = getString(obj, "title", "");
        List<WikiBlock.ShowcaseItem> items = new ArrayList<>();
        if (obj.has("items") && obj.get("items").isJsonArray()) {
            for (JsonElement elem : obj.getAsJsonArray("items")) {
                if (elem.isJsonObject()) {
                    JsonObject itemObj = elem.getAsJsonObject();
                    items.add(new WikiBlock.ShowcaseItem(
                            getString(itemObj, "item", ""),
                            getString(itemObj, "label", ""),
                            getString(itemObj, "target", "")));
                } else if (elem.isJsonPrimitive()) {
                    items.add(new WikiBlock.ShowcaseItem(elem.getAsString(), "", ""));
                }
            }
        }
        return new WikiBlock.ItemShowcase(title, items);
    }

    private static WikiBlock.MachineRecipe parseMachineRecipe(JsonObject obj) {
        String machine = getString(obj, "machine", "");
        String unit = getString(obj, "energy_unit", "");
        long rate = wholeNumber(obj, "energy_per_tick");
        long total = wholeNumber(obj, "total_energy");
        if (!obj.has("energy_unit")) {
            // Only the 3.9.9 schema has a unitless signed-int rate. Never infer FE.
            if (obj.has("total_energy") || rate > Integer.MAX_VALUE) {
                throw new IllegalArgumentException(machine + " requires energy_unit");
            }
            unit = "EU";
        }
        return new WikiBlock.MachineRecipe(
                machine,
                getString(obj, "machine_name", ""),
                parseItemStacks(obj.get("inputs")),
                parseItemStacks(obj.get("outputs")),
                rate,
                Math.toIntExact(wholeNumber(obj, "duration_ticks")),
                getString(obj, "fluid_input", ""),
                getString(obj, "fluid_output", ""),
                WikiBlock.ProgressStyle.fromString(getString(obj, "progress_style", "arrow")),
                unit,
                total);
    }

    private static long wholeNumber(JsonObject obj, String key) {
        if (!obj.has(key)) return 0;
        JsonElement value = obj.get(key);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected integer for " + key);
        }
        try {
            return value.getAsBigDecimal().longValueExact();
        } catch (ArithmeticException | NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid integer for " + key + ": " + value, ex);
        }
    }

    private static List<WikiItemStack> parseItemStacks(JsonElement elem) {
        if (elem == null || !elem.isJsonArray()) {
            return List.of();
        }
        List<WikiItemStack> result = new ArrayList<>();
        for (JsonElement child : elem.getAsJsonArray()) {
            if (child.isJsonObject()) {
                JsonObject stackObj = child.getAsJsonObject();
                result.add(new WikiItemStack(
                        getString(stackObj, "item", ""),
                        getInt(stackObj, "count", 1),
                        getString(stackObj, "label", ""),
                        getString(stackObj, "target", "")));
            } else if (child.isJsonPrimitive()) {
                result.add(WikiItemStack.of(child.getAsString()));
            }
        }
        return result;
    }

    private static LocalizedText parseLocalizedText(JsonElement elem) {
        if (elem == null || elem.isJsonNull()) {
            return LocalizedText.EMPTY;
        }
        if (elem.isJsonPrimitive()) {
            return LocalizedText.ofSingle(elem.getAsString());
        }
        if (elem.isJsonObject()) {
            Map<String, String> map = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : elem.getAsJsonObject().entrySet()) {
                if (entry.getValue().isJsonPrimitive()) {
                    map.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
            return LocalizedText.of(map);
        }
        return LocalizedText.EMPTY;
    }

    private static List<String> parseStringList(JsonElement elem) {
        if (elem == null || !elem.isJsonArray()) {
            return List.of();
        }
        List<String> list = new ArrayList<>();
        for (JsonElement child : elem.getAsJsonArray()) {
            if (child.isJsonPrimitive()) {
                list.add(child.getAsString());
            }
        }
        return list;
    }

    private static String getString(JsonObject obj, String key, String fallback) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            return obj.get(key).getAsString();
        }
        return fallback;
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        if (obj.has(key) && obj.get(key).isJsonPrimitive()) {
            try {
                return obj.get(key).getAsInt();
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}
