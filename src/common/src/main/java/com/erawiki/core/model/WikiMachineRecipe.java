package com.erawiki.core.model;

import java.util.List;

/**
 * Machine processing recipe model shared by {@link WikiBlock.MachineRecipe} and
 * {@link com.erawiki.core.api.EraRecipeProvider}.
 *
 * @param machine machine block/item ID (e.g. {@code mhera:macerator})
 * @param machineName display name of the machine
 * @param inputs input item stacks
 * @param outputs output item stacks
 * @param energyPerTick EU/t (or energy/t) consumption
 * @param durationTicks processing duration in ticks
 * @param fluidInput optional fluid input label (e.g. {@code 1000 mB Water})
 * @param fluidOutput optional fluid output label
 * @param progressStyle visual progress bar style
 */
public record WikiMachineRecipe(
        String machine,
        String machineName,
        List<WikiItemStack> inputs,
        List<WikiItemStack> outputs,
        int energyPerTick,
        int durationTicks,
        String fluidInput,
        String fluidOutput,
        WikiBlock.ProgressStyle progressStyle) {

    public WikiMachineRecipe {
        machine = machine == null ? "" : machine.trim();
        machineName = machineName == null ? "" : machineName;
        inputs = inputs == null ? List.of() : List.copyOf(inputs);
        outputs = outputs == null ? List.of() : List.copyOf(outputs);
        energyPerTick = Math.max(0, energyPerTick);
        durationTicks = Math.max(0, durationTicks);
        fluidInput = fluidInput == null ? "" : fluidInput;
        fluidOutput = fluidOutput == null ? "" : fluidOutput;
        progressStyle = progressStyle == null ? WikiBlock.ProgressStyle.ARROW : progressStyle;
    }

    /** Converts this DTO into a renderable {@link WikiBlock.MachineRecipe} block. */
    public WikiBlock.MachineRecipe toBlock() {
        return new WikiBlock.MachineRecipe(
                machine,
                machineName,
                inputs,
                outputs,
                energyPerTick,
                durationTicks,
                fluidInput,
                fluidOutput,
                progressStyle);
    }

    /** Returns {@code true} if any output stack matches the given item ID. */
    public boolean produces(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return false;
        }
        String normalized = itemId.trim();
        for (WikiItemStack stack : outputs) {
            if (stack.item().equalsIgnoreCase(normalized)) {
                return true;
            }
        }
        return false;
    }

    /** Returns {@code true} if any input stack matches the given item ID. */
    public boolean consumes(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return false;
        }
        String normalized = itemId.trim();
        for (WikiItemStack stack : inputs) {
            if (stack.item().equalsIgnoreCase(normalized)) {
                return true;
            }
        }
        return false;
    }
}
