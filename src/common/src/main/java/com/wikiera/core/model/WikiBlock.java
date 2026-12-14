package com.wikiera.core.model;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Sealed hierarchy representing all 11 content block types supported by the Wikiera JSON contract.
 */
public sealed interface WikiBlock
        permits WikiBlock.Heading,
                WikiBlock.Paragraph,
                WikiBlock.Bullets,
                WikiBlock.Callout,
                WikiBlock.Table,
                WikiBlock.ItemShowcase,
                WikiBlock.Recipe,
                WikiBlock.MachineRecipe,
                WikiBlock.Code,
                WikiBlock.Image,
                WikiBlock.Divider {

    /** Returns the canonical JSON {@code type} discriminator for this block. */
    String type();

    /** Visual callout severity style. */
    enum CalloutStyle {
        INFO("info"),
        TIP("tip"),
        WARNING("warning"),
        DANGER("danger");

        private final String id;

        CalloutStyle(String id) {
            this.id = id;
        }

        /** Canonical JSON identifier. */
        public String id() {
            return id;
        }

        /** Parses a style string case-insensitively, defaulting to {@link #INFO}. */
        public static CalloutStyle fromString(String raw) {
            if (raw == null) {
                return INFO;
            }
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "tip" -> TIP;
                case "warning", "warn" -> WARNING;
                case "danger", "error", "hazard" -> DANGER;
                default -> INFO;
            };
        }
    }

    /** Visual progress bar icon style for {@link MachineRecipe}. */
    enum ProgressStyle {
        ARROW("arrow"),
        MACERATE("macerate"),
        COMPRESS("compress"),
        EXTRACT("extract"),
        SMELT("smelt"),
        ENERGY("energy");

        private final String id;

        ProgressStyle(String id) {
            this.id = id;
        }

        /** Canonical JSON identifier. */
        public String id() {
            return id;
        }

        /** Parses a progress style string case-insensitively, defaulting to {@link #ARROW}. */
        public static ProgressStyle fromString(String raw) {
            if (raw == null) {
                return ARROW;
            }
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "macerate" -> MACERATE;
                case "compress" -> COMPRESS;
                case "extract" -> EXTRACT;
                case "smelt" -> SMELT;
                case "energy" -> ENERGY;
                default -> ARROW;
            };
        }
    }

    /** 1. {@code heading}: sub-heading inside a section (level 1..3). */
    record Heading(int level, String text) implements WikiBlock {
        public Heading {
            level = Math.max(1, Math.min(3, level));
            text = text == null ? "" : text;
        }

        @Override
        public String type() {
            return "heading";
        }
    }

    /** 2. {@code paragraph}: rich-text paragraph supporting inline {@code §<...>} directives. */
    record Paragraph(String text) implements WikiBlock {
        public Paragraph {
            text = text == null ? "" : text;
        }

        @Override
        public String type() {
            return "paragraph";
        }
    }

    /** 3. {@code bullets}: unordered list where each item supports inline rich text. */
    record Bullets(List<String> items) implements WikiBlock {
        public Bullets {
            items = items == null ? List.of() : List.copyOf(items);
        }

        @Override
        public String type() {
            return "bullets";
        }
    }

    /** 4. {@code callout}: highlighted info/tip/warning/danger box. */
    record Callout(CalloutStyle style, String title, String text) implements WikiBlock {
        public Callout {
            style = style == null ? CalloutStyle.INFO : style;
            title = title == null ? "" : title;
            text = text == null ? "" : text;
        }

        @Override
        public String type() {
            return "callout";
        }
    }

    /** 5. {@code table}: structured data table with headers and rows. */
    record Table(List<String> headers, List<List<String>> rows) implements WikiBlock {
        public Table {
            headers = headers == null ? List.of() : List.copyOf(headers);
            if (rows == null) {
                rows = List.of();
            } else {
                rows = rows.stream()
                        .map(row -> row == null ? List.<String>of() : List.copyOf(row))
                        .toList();
            }
        }

        @Override
        public String type() {
            return "table";
        }
    }

    /** Single item entry inside an {@link ItemShowcase} block. */
    record ShowcaseItem(String item, String label, String target) {
        public ShowcaseItem {
            item = item == null ? "" : item.trim();
            label = label == null ? "" : label;
            target = target == null ? "" : target.trim();
        }

        /** Attempts to parse the optional navigation target anchor. */
        public Optional<WikiAnchor> targetAnchor(String defaultNamespace) {
            return WikiAnchor.tryParse(target, defaultNamespace);
        }
    }

    /** 6. {@code item_showcase}: interactive grid/row of clickable item cards. */
    record ItemShowcase(String title, List<ShowcaseItem> items) implements WikiBlock {
        public ItemShowcase {
            title = title == null ? "" : title;
            items = items == null ? List.of() : List.copyOf(items);
        }

        @Override
        public String type() {
            return "item_showcase";
        }
    }

    /** 7. {@code recipe}: live crafting/smelting recipe viewer resolved from Minecraft RecipeManager. */
    record Recipe(String item, String title) implements WikiBlock {
        public Recipe {
            item = item == null ? "" : item.trim();
            title = title == null ? "" : title;
        }

        @Override
        public String type() {
            return "recipe";
        }
    }

    /** 8. {@code machine_recipe}: custom industrial machine processing recipe display. */
    record MachineRecipe(
            String machine,
            String machineName,
            List<WikiItemStack> inputs,
            List<WikiItemStack> outputs,
            long energyPerTickLong,
            int durationTicks,
            String fluidInput,
            String fluidOutput,
            ProgressStyle progressStyle,
            String energyUnit,
            long totalEnergy)
            implements WikiBlock {

        /** 3.9.9 binary contract. The old constructor always describes EU. */
        public MachineRecipe(String machine, String machineName, List<WikiItemStack> inputs,
                List<WikiItemStack> outputs, int energyPerTick, int durationTicks,
                String fluidInput, String fluidOutput, ProgressStyle progressStyle) {
            this(machine, machineName, inputs, outputs, Math.max(0, energyPerTick),
                    Math.max(0, durationTicks), fluidInput, fluidOutput, progressStyle, "EU");
        }

        /** Creates a fixed-rate recipe with an explicit unit and a checked total. */
        public MachineRecipe(String machine, String machineName, List<WikiItemStack> inputs,
                List<WikiItemStack> outputs, long energyPerTickLong, int durationTicks,
                String fluidInput, String fluidOutput, ProgressStyle progressStyle, String energyUnit) {
            this(machine, machineName, inputs, outputs, energyPerTickLong, durationTicks,
                    fluidInput, fluidOutput, progressStyle, energyUnit, 0);
        }

        /** Legacy view. Consumers of 4.x recipes should use energyPerTickLong(). */
        public int energyPerTick() {
            return (int) Math.min(Integer.MAX_VALUE, energyPerTickLong);
        }

        public MachineRecipe {
            machine = machine == null ? "" : machine.trim();
            machineName = machineName == null ? "" : machineName;
            inputs = inputs == null ? List.of() : List.copyOf(inputs);
            outputs = outputs == null ? List.of() : List.copyOf(outputs);
            totalEnergy = WikiMachineRecipe.checkedTotal(energyPerTickLong, durationTicks, energyUnit, totalEnergy);
            fluidInput = fluidInput == null ? "" : fluidInput;
            fluidOutput = fluidOutput == null ? "" : fluidOutput;
            progressStyle = progressStyle == null ? ProgressStyle.ARROW : progressStyle;
        }

        /** Converts this block into a {@link WikiMachineRecipe} DTO. */
        public WikiMachineRecipe toMachineRecipe() {
            return new WikiMachineRecipe(
                    machine,
                    machineName,
                    inputs,
                    outputs,
                    energyPerTickLong,
                    durationTicks,
                    fluidInput,
                    fluidOutput,
                    progressStyle,
                    energyUnit,
                    totalEnergy);
        }

        @Override
        public String type() {
            return "machine_recipe";
        }
    }

    /** 9. {@code code}: monospace code block with optional language tag and title. */
    record Code(String language, String title, List<String> lines) implements WikiBlock {
        public Code {
            language = language == null ? "" : language.trim();
            title = title == null ? "" : title;
            lines = lines == null ? List.of() : List.copyOf(lines);
        }

        @Override
        public String type() {
            return "code";
        }
    }

    /** 10. {@code image}: texture illustration with explicit logical dimensions and caption. */
    record Image(String texture, int width, int height, String caption) implements WikiBlock {
        public Image {
            texture = texture == null ? "" : texture.trim();
            width = Math.max(1, width);
            height = Math.max(1, height);
            caption = caption == null ? "" : caption;
        }

        @Override
        public String type() {
            return "image";
        }
    }

    /** 11. {@code divider}: horizontal rule separating visual sections. */
    record Divider() implements WikiBlock {
        /** Shared singleton instance. */
        public static final Divider INSTANCE = new Divider();

        @Override
        public String type() {
            return "divider";
        }
    }
}
