package com.wikiera.core.loader;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.wikiera.core.model.WikiBlock;
import com.wikiera.core.model.WikiMachineRecipe;
import org.junit.jupiter.api.Test;

class RecipeEnergyTest {
    private static JsonObject recipe() {
        JsonObject json = new JsonObject();
        json.addProperty("type", "machine_recipe");
        json.addProperty("machine", "mhera:macerator");
        return json;
    }

    private static WikiBlock.MachineRecipe read(JsonObject data) {
        return (WikiBlock.MachineRecipe) WikiJsonLoader.parseBlock(data);
    }

    @Test
    void legacyJsonAndBothOldConstructorsPreserveEu() {
        JsonObject data = recipe();
        data.addProperty("energy_per_tick", 2);
        data.addProperty("duration_ticks", 300);
        var card = read(data);
        assertEquals("EU", card.energyUnit());
        assertEquals(2, card.energyPerTick());
        assertEquals(600L, card.totalEnergy());
        assertEquals(new WikiBlock.MachineRecipe("mhera:macerator", "", null, null, 2, 300, "", "", null), card);
        var legacy = new WikiMachineRecipe("mhera:macerator", "", null, null, 2, 300, "", "", null);
        assertEquals(legacy, card.toMachineRecipe());
    }

    @Test
    void blockAndProviderAgreeBeyondIntRange() {
        for (String unit : new String[]{"FE", "KU", "HU"}) {
            JsonObject data = recipe();
            data.addProperty("energy_unit", unit);
            data.addProperty("energy_per_tick", 4_000_000_000L);
            data.addProperty("duration_ticks", 200);
            var recipe = new WikiMachineRecipe("mhera:macerator", "", null, null,
                    4_000_000_000L, 200, "", "", null, unit);
            assertEquals(recipe, read(data).toMachineRecipe());
            assertEquals(800_000_000_000L, recipe.totalEnergy());
            assertEquals(4_000_000_000L, recipe.toBlock().energyPerTickLong());
            assertEquals(Integer.MAX_VALUE, recipe.energyPerTick());
        }
    }

    @Test
    void totalOnlyNeverInfersAPowerOrDuration() {
        JsonObject data = recipe();
        data.addProperty("energy_unit", "FE");
        data.addProperty("total_energy", Long.MAX_VALUE);
        var card = read(data).toMachineRecipe().toBlock();
        assertEquals(Long.MAX_VALUE, card.totalEnergy());
        assertEquals(0, card.durationTicks());
        assertEquals(0L, card.energyPerTickLong());
    }

    @Test
    void rejectsUnknownUnitsMissingModernUnitsConflictsAndUnsafeNumbers() {
        JsonObject data = recipe();
        data.addProperty("total_energy", 20);
        assertThrows(IllegalArgumentException.class, () -> read(data));
        data.addProperty("energy_unit", "unknown");
        assertThrows(IllegalArgumentException.class, () -> read(data));
        data.addProperty("energy_unit", "FE");
        data.addProperty("duration_ticks", 2);
        data.addProperty("energy_per_tick", 9);
        assertThrows(IllegalArgumentException.class, () -> read(data));
        data.remove("total_energy");
        data.addProperty("energy_per_tick", Long.MAX_VALUE);
        assertThrows(ArithmeticException.class, () -> read(data));
        for (Number invalid : new Number[]{-1, 1.5, java.math.BigInteger.ONE.shiftLeft(63)}) {
            data.addProperty("energy_per_tick", invalid);
            assertThrows(IllegalArgumentException.class, () -> read(data));
        }
    }
}
