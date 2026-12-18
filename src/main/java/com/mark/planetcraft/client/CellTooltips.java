package com.mark.planetcraft.client;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.storage.PlanetCells;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Adds the planetary capacity to AE2 spatial cell tooltips. */
@EventBusSubscriber(modid = PlanetCraftMod.MODID, value = Dist.CLIENT)
public final class CellTooltips {
    private CellTooltips() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (!PlanetCells.isUsable(event.getItemStack())) return;
        event.getToolTip().add(Component.literal(String.format("Adds %,d items to the planetary pool",
                PlanetCells.capacity(event.getItemStack()))).withStyle(ChatFormatting.AQUA));
    }
}
