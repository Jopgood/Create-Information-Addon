package com.jopgood.cfwinfo.common.data;

import com.jopgood.cfwinfo.common.compat.CuriosCompat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public class TankDataManager {

    /** Namespace of Create: Stuff 'N Additions. */
    private static final String CSA_NAMESPACE = "create_sa";

    /**
     * Create: Stuff 'N Additions item ids that can hold fuel. Identity detection recognises a tank
     * even when empty, since CS&A only writes the "tagFuel"/"tagWater" NBT once a tank has content.
     * Update if CS&A adds or renames fuel-holding items.
     */
    private static final Set<String> FUEL_CAPABLE_ITEMS = Set.of(
            "andesite_jetpack_chestplate",
            "brass_jetpack_chestplate",
            "netherite_jetpack_chestplate",
            "curios_jetpack",
            "andesite_exoskeleton_chestplate",
            "brass_exoskeleton_chestplate",
            "netherite_exoskeleton_chestplate",
            "portable_drill",
            "small_fueling_tank",
            "medium_fueling_tank",
            "large_fueling_tank",
            "creative_filling_tank",
            "flamethrower",
            "grapplin_whisk"
    );

    /**
     * Create: Stuff 'N Additions item ids that can hold water. See {@link #FUEL_CAPABLE_ITEMS}.
     */
    private static final Set<String> WATER_CAPABLE_ITEMS = Set.of(
            "brass_jetpack_chestplate",
            "copper_jetpack_chestplate",
            "netherite_jetpack_chestplate",
            "curios_jetpack",
            "brass_exoskeleton_chestplate",
            "copper_exoskeleton_chestplate",
            "netherite_exoskeleton_chestplate",
            "portable_drill",
            "small_filling_tank",
            "medium_filling_tank",
            "large_filling_tank",
            "creative_filling_tank",
            "block_picker"
    );

    /**
     * Standalone CS&A tanks that store water in {@code tagStock} (not {@code tagWater}). Their
     * capacity is a configurable world variable, so we never hardcode it — see {@link #stockFraction}.
     */
    private static final Set<String> WATER_STOCK_TANKS = Set.of(
            "small_filling_tank", "medium_filling_tank", "large_filling_tank");

    /** Standalone CS&A tanks that store fuel in {@code tagStock}. See {@link #WATER_STOCK_TANKS}. */
    private static final Set<String> FUEL_STOCK_TANKS = Set.of(
            "small_fueling_tank", "medium_fueling_tank", "large_fueling_tank");

    /** Infinite creative water tank: it holds no {@code tagStock} and always reads as full. */
    private static final String CREATIVE_FILLING_TANK = "creative_filling_tank";

    /** Curios slot for CS&A's own Back Jetpack. */
    private static final String CURIOS_BACK_SLOT = "back";

    /** Curios slot that the Create SA Curios Jetpacks addon puts CS&A's chest jetpacks in. */
    private static final String CURIOS_BODY_SLOT = "body";

    /** Capacity of the jetpack/exoskeleton {@code tagFuel}/{@code tagWater} bars. */
    private static final double TAG_LEVEL_CAPACITY = 1600.0;

    /** Max width of a vanilla item durability bar; CS&A scales {@code tagStock} to this. */
    private static final int ITEM_BAR_MAX = 13;

    /**
     * CS&A 2.1.4+ stopped storing fuel/water as {@code tagFuel}/{@code tagWater} NBT and instead
     * exposes a NeoForge {@link IFluidHandlerItem} on jetpacks/exoskeletons/drill (and tanks),
     * holding fuel as {@code minecraft:lava} and water as {@code minecraft:water}. We match these
     * fluids directly — CS&A defines {@code fuel_fluid}/{@code water_fluid} fluid tags, but those
     * datapack tags aren't reliably bound on the built-in fluid holders client-side, and CS&A's own
     * code keys off {@link Fluids#LAVA}/{@link Fluids#WATER} anyway.
     */
    private static final Fluid FUEL_FLUID = Fluids.LAVA;
    private static final Fluid WATER_FLUID = Fluids.WATER;

    /** CS&A shows fuel/water "level" as the stored fluid amount in mB times this factor. */
    private static final double MB_TO_LEVEL = 0.1;

    /** Registry path if {@code stack} is a CS&A item, otherwise {@code null}. */
    private static String csaPath(ItemStack stack) {
        if (stack.isEmpty()) return null;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return CSA_NAMESPACE.equals(id.getNamespace()) ? id.getPath() : null;
    }

    private static double readTag(ItemStack stack, String key) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getDouble(key);
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    /**
     * Fill fraction (0..1) of a CS&A standalone tank. Read from the item's own capacity-aware bar
     * ({@code getBarWidth}/13) so we honour CS&A's configurable tank capacities rather than guessing
     * a maximum. Client-only (the bar reads the local player), which is fine for the HUD overlay.
     */
    private static double stockFraction(ItemStack stack) {
        return clamp01(stack.getItem().getBarWidth(stack) / (double) ITEM_BAR_MAX);
    }

    /**
     * Summed {amount, capacity} in mB over the stack's fluid-handler tanks holding {@code fluid},
     * or {@code null} if the stack has no fluid handler (e.g. pre-2.1.4 CS&A, which stored levels
     * in NBT instead — callers fall back to the legacy NBT read).
     */
    private static double[] fluidTotals(ItemStack stack, Fluid fluid) {
        IFluidHandlerItem handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null) return null;
        double amount = 0.0, capacity = 0.0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            FluidStack inTank = handler.getFluidInTank(tank);
            if (!inTank.isEmpty() && inTank.getFluid() == fluid) {
                amount += inTank.getAmount();
                capacity += handler.getTankCapacity(tank);
            }
        }
        return new double[]{amount, capacity};
    }

    /** True if the stack is a known CS&A item whose registry path is in {@code knownItems}. */
    private static boolean isKnownCsaItem(ItemStack itemStack, Set<String> knownItems) {
        if (itemStack.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(itemStack.getItem());
        return CSA_NAMESPACE.equals(id.getNamespace()) && knownItems.contains(id.getPath());
    }

    public static boolean canItemStoreFuel(ItemStack itemStack) {
        if (itemStack.isEmpty()) return false;
        CustomData customData = itemStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        // Tag presence covers items that currently hold fuel; identity covers empty tanks.
        return customData.copyTag().contains("tagFuel") || isKnownCsaItem(itemStack, FUEL_CAPABLE_ITEMS);
    }

    public static boolean canItemStoreWater(ItemStack itemStack) {
        if (itemStack.isEmpty()) return false;
        CustomData customData = itemStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        // Tag presence covers items that currently hold water; identity covers empty tanks.
        return customData.copyTag().contains("tagWater") || isKnownCsaItem(itemStack, WATER_CAPABLE_ITEMS);
    }

    public static boolean isTank(ItemStack itemStack) {
        return canItemStoreFuel(itemStack) || canItemStoreWater(itemStack);
    }

    /** The tanks the player is using, in display order: Curios back slot, Curios body slot, chest slot, main hand. */
    public static List<ItemStack> getActiveTanks(Player player) {
        return Stream.of(
                        CuriosCompat.findItem(player, CURIOS_BACK_SLOT, TankDataManager::isTank),
                        CuriosCompat.findItem(player, CURIOS_BODY_SLOT, TankDataManager::isTank),
                        player.getItemBySlot(EquipmentSlot.CHEST),
                        player.getMainHandItem())
                .filter(TankDataManager::isTank)
                .toList();
    }

    /** Displayed fuel level: fluid amount (CS&A 2.1.4+) else {@code tagStock}/{@code tagFuel} NBT. */
    public static double getFuelLevel(ItemStack itemStack) {
        double[] totals = fluidTotals(itemStack, FUEL_FLUID);
        if (totals != null) return Math.round(totals[0] * MB_TO_LEVEL);
        String path = csaPath(itemStack);
        boolean stockTank = path != null && FUEL_STOCK_TANKS.contains(path);
        return readTag(itemStack, stockTank ? "tagStock" : "tagFuel");
    }

    /** Displayed water level: fluid amount (CS&A 2.1.4+) else {@code tagStock}/{@code tagWater} NBT. */
    public static double getWaterLevel(ItemStack itemStack) {
        double[] totals = fluidTotals(itemStack, WATER_FLUID);
        if (totals != null) return Math.round(totals[0] * MB_TO_LEVEL);
        String path = csaPath(itemStack);
        boolean stockTank = path != null && WATER_STOCK_TANKS.contains(path);
        return readTag(itemStack, stockTank ? "tagStock" : "tagWater");
    }

    /** Fuel fill fraction (0..1) for the sprite bar. Tank items scale by their (configurable) capacity. */
    public static double getFuelFraction(ItemStack itemStack) {
        if (itemStack.isEmpty()) return 0.0;
        double[] totals = fluidTotals(itemStack, FUEL_FLUID);
        if (totals != null) return totals[1] > 0 ? clamp01(totals[0] / totals[1]) : 0.0;
        String path = csaPath(itemStack);
        if (path != null && FUEL_STOCK_TANKS.contains(path)) return stockFraction(itemStack);
        return clamp01(readTag(itemStack, "tagFuel") / TAG_LEVEL_CAPACITY);
    }

    /** Water fill fraction (0..1) for the sprite bar. Tank items scale by their (configurable) capacity. */
    public static double getWaterFraction(ItemStack itemStack) {
        if (itemStack.isEmpty()) return 0.0;
        String path = csaPath(itemStack);
        if (CREATIVE_FILLING_TANK.equals(path)) return 1.0; // infinite tank: always full
        double[] totals = fluidTotals(itemStack, WATER_FLUID);
        if (totals != null) return totals[1] > 0 ? clamp01(totals[0] / totals[1]) : 0.0;
        if (path != null && WATER_STOCK_TANKS.contains(path)) return stockFraction(itemStack);
        return clamp01(readTag(itemStack, "tagWater") / TAG_LEVEL_CAPACITY);
    }

}
