package com.wikiera.core.model;

import java.util.List;

/**
 * Machine processing recipe model shared by {@link WikiBlock.MachineRecipe} and
 * {@link com.wikiera.core.api.EraRecipeProvider}.
 *
 * @param machine machine block/item ID (e.g. {@code mhera:macerator})
 * @param machineName display name of the machine
 * @param inputs input item stacks
 * @param outputs output item stacks
 * @param energyPerTickLong fixed power per tick, or zero for a total-only recipe
 * @param energyUnit explicit energy unit, without /t
 * @param totalEnergy total cost or zero to derive it from power and duration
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
        long energyPerTickLong,
        int durationTicks,
        String fluidInput,
        String fluidOutput,
        WikiBlock.ProgressStyle progressStyle,
        String energyUnit,
        long totalEnergy) {

    /** 3.9.9 binary contract. The old constructor always describes EU. */
    public WikiMachineRecipe(String machine, String machineName, List<WikiItemStack> inputs,
            List<WikiItemStack> outputs, int energyPerTick, int durationTicks,
            String fluidInput, String fluidOutput, WikiBlock.ProgressStyle progressStyle) {
        this(machine, machineName, inputs, outputs, Math.max(0, energyPerTick),
                Math.max(0, durationTicks), fluidInput, fluidOutput, progressStyle, "EU");
    }

    /** Creates a fixed-rate recipe with an explicit unit and a checked total. */
    public WikiMachineRecipe(String machine, String machineName, List<WikiItemStack> inputs,
            List<WikiItemStack> outputs, long energyPerTickLong, int durationTicks,
            String fluidInput, String fluidOutput, WikiBlock.ProgressStyle progressStyle, String energyUnit) {
        this(machine, machineName, inputs, outputs, energyPerTickLong, durationTicks,
                fluidInput, fluidOutput, progressStyle, energyUnit, 0);
    }

    /** Legacy view. Consumers of 4.x recipes should use energyPerTickLong(). */
    public int energyPerTick() {
        return (int) Math.min(Integer.MAX_VALUE, energyPerTickLong);
    }

    public WikiMachineRecipe {
        machine = machine == null ? "" : machine.trim();
        machineName = machineName == null ? "" : machineName;
        inputs = inputs == null ? List.of() : List.copyOf(inputs);
        outputs = outputs == null ? List.of() : List.copyOf(outputs);
        totalEnergy = WikiMachineRecipe.checkedTotal(energyPerTickLong, durationTicks, energyUnit, totalEnergy);
        fluidInput = fluidInput == null ? "" : fluidInput;
        fluidOutput = fluidOutput == null ? "" : fluidOutput;
        progressStyle = progressStyle == null ? WikiBlock.ProgressStyle.ARROW : progressStyle;
    }

    static long checkedTotal(long rate, int ticks, String unit, long total) {
        if (unit == null || !List.of("FE", "HU", "KU", "EU").contains(unit)) {
            throw new IllegalArgumentException("Unknown energy_unit: " + unit);
        }
        if (rate < 0 || ticks < 0 || total < 0) {
            throw new IllegalArgumentException("Negative energy or duration");
        }
        if (rate == 0 || ticks == 0) return total;
        long computed = Math.multiplyExact(rate, ticks);
        if (total != 0 && total != computed) {
            throw new IllegalArgumentException("total_energy conflicts with energy_per_tick and duration_ticks");
        }
        return computed;
    }

    /** Converts this DTO into a renderable {@link WikiBlock.MachineRecipe} block. */
    public WikiBlock.MachineRecipe toBlock() {
        return new WikiBlock.MachineRecipe(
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
