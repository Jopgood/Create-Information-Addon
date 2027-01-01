package com.jopgood.cfwinfo.common.compat;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

import java.util.function.Predicate;

/** Reads worn Curios slots. Curios is optional, so its classes are only touched once it is known to be loaded. */
public final class CuriosCompat {

    private static final String MOD_ID = "curios";

    private CuriosCompat() {
    }

    /** First item in the Curios {@code slot} that matches {@code filter}, or an empty stack. */
    public static ItemStack findItem(Player player, String slot, Predicate<ItemStack> filter) {
        return ModList.get().isLoaded(MOD_ID) ? Api.findItem(player, slot, filter) : ItemStack.EMPTY;
    }

    /** Separate class so that the JVM never resolves Curios types when the mod is absent. */
    private static final class Api {
        static ItemStack findItem(Player player, String slot, Predicate<ItemStack> filter) {
            return CuriosApi.getCuriosInventory(player)
                    .flatMap(inventory -> inventory.findCurios(slot).stream()
                            .map(SlotResult::stack)
                            .filter(filter)
                            .findFirst())
                    .orElse(ItemStack.EMPTY);
        }
    }
}
