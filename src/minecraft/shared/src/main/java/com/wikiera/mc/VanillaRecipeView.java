package com.wikiera.mc;

import java.util.Collections;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/**
 * Version-neutral representation of a vanilla crafting or furnace recipe queried from
 * the active client {@code RecipeManager}.
 */
public final class VanillaRecipeView {

    public enum Kind {
        CRAFTING_SHAPED,
        CRAFTING_SHAPELESS,
        SMELTING,
        BLASTING,
        SMOKING
    }

    private final String id;
    private final Kind kind;
    private final List<List<ItemStack>> inputs;
    private final ItemStack output;
    private final int cookingTime;
    private final float experience;

    public VanillaRecipeView(
            String id,
            Kind kind,
            List<List<ItemStack>> inputs,
            ItemStack output,
            int cookingTime,
            float experience) {
        this.id = id == null ? "" : id;
        this.kind = kind == null ? Kind.CRAFTING_SHAPELESS : kind;
        this.inputs = inputs == null ? Collections.emptyList() : inputs;
        this.output = output == null ? ItemStack.EMPTY : output;
        this.cookingTime = cookingTime;
        this.experience = experience;
    }

    public String id() {
        return id;
    }

    public Kind kind() {
        return kind;
    }

    /**
     * For crafting recipes: up to 9 slots in row-major 3x3 order (empty inner list = empty slot).
     * For smelting/blasting/smoking: 1 slot containing valid ingredient alternatives.
     */
    public List<List<ItemStack>> inputs() {
        return inputs;
    }

    public ItemStack output() {
        return output;
    }

    public int cookingTime() {
        return cookingTime;
    }

    public float experience() {
        return experience;
    }

    public boolean isCrafting() {
        return kind == Kind.CRAFTING_SHAPED || kind == Kind.CRAFTING_SHAPELESS;
    }
}
