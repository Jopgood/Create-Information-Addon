package com.jopgood.cfwinfo.client.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

import com.jopgood.cfwinfo.common.data.TankDataManager;

/**
 * Helper class for generating GUI components related to tank information.
 * Handles tooltip generation and formatting for overlay displays.
 */
public class TankGuiHelper {

    /**
     * Generates tooltip components for tank information display
     * @param player The player to check for tank information
     * @return List of components to display in the overlay
     */
    public static List<Component> generateTankTooltip(Player player) {
        List<ItemStack> tanks = TankDataManager.getActiveTanks(player);
        if (tanks.isEmpty()) {
            return List.of(Component.literal("No Tank Equipment").withStyle(ChatFormatting.GRAY));
        }

        List<Component> tooltip = new ArrayList<>();
        tooltip.add(Component.literal("Tank Monitor:").withStyle(ChatFormatting.WHITE));
        tanks.forEach(tank -> addItemTooltip(tooltip, tank));
        return tooltip;
    }

    /**
     * Generates tooltip with spacing for better readability
     * @param player The player to check for tank information
     * @return List of components with spacing applied
     */
    public static List<Component> generateTooltipWithSpacing(Player player) {
        List<Component> baseTooltip = generateTankTooltip(player);
        List<Component> spacedTooltip = new ArrayList<>();

        Component spacing = Component.literal("    ");

        for (Component component : baseTooltip) {
            spacedTooltip.add(spacing.plainCopy().append(component));
        }

        return spacedTooltip;
    }

    /**
     * Adds the item's name and a line for each fluid it can hold
     * @param tooltip The tooltip list to add to
     * @param item The tank item to describe
     */
    private static void addItemTooltip(List<Component> tooltip, ItemStack item) {
        tooltip.add(Component.literal(item.getHoverName().getString()).withStyle(ChatFormatting.WHITE));

        if (TankDataManager.canItemStoreWater(item)) {
            Component waterText = Component.literal("  Water: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatLevel(TankDataManager.getWaterLevel(item)))
                            .withStyle(ChatFormatting.AQUA));
            tooltip.add(waterText);
        }
        
        if (TankDataManager.canItemStoreFuel(item)) {
            Component fuelText = Component.literal("  Fuel: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatLevel(TankDataManager.getFuelLevel(item)))
                            .withStyle(ChatFormatting.GOLD));
            tooltip.add(fuelText);
        }
    }

    /**
     * Formats level values for display
     * @param level The level value to format
     * @return Formatted string representation
     */
    private static String formatLevel(double level) {
        return level == (int) level ? 
            String.valueOf((int) level) : 
            String.format("%.1f", level);
    }

    /**
     * Checks if tank information is available for the current player
     * @return true if tank information can be displayed
     */
    public static boolean canDisplayTankInfo() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;

        return player != null && !TankDataManager.getActiveTanks(player).isEmpty();
    }
}
