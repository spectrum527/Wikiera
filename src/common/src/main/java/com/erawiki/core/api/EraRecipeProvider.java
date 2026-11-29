package com.erawiki.core.api;

import com.erawiki.core.model.WikiMachineRecipe;
import java.util.List;

/**
 * Optional Java SPI discovered via {@link java.util.ServiceLoader} that supplies dynamic
 * machine processing recipes to EraWiki's recipe and "Uses" viewer.
 *
 * <p>Register implementations in
 * {@code META-INF/services/com.erawiki.core.api.EraRecipeProvider}.
 */
public interface EraRecipeProvider {

    /** Unique provider identifier (e.g. {@code mhera:machines}). */
    String id();

    /**
     * Returns all machine recipes that produce the given item ID.
     *
     * @param itemId item registry ID (e.g. {@code mhera:crushed_iron_ore})
     * @return list of matching recipes (never null)
     */
    List<WikiMachineRecipe> getRecipesForOutput(String itemId);

    /**
     * Returns all machine recipes that consume the given item ID as an input.
     *
     * @param itemId item registry ID (e.g. {@code minecraft:raw_iron})
     * @return list of matching recipes (never null)
     */
    List<WikiMachineRecipe> getRecipesForInput(String itemId);
}
