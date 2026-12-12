package com.mark.planetcraft.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Tiered Probe Sonde (T1-T4) equipped alongside a Satellite to scan underground materials.
 * T1 = 10 blocks deep; each higher tier doubles depth (10, 20, 40, 80).
 */
public class ProbeSondeItem extends Item {
    private final int tier;
    private final int scanDepth;

    public ProbeSondeItem(int tier, Properties properties) {
        super(properties.stacksTo(1));
        this.tier = tier;
        this.scanDepth = 10 * (1 << (tier - 1));
    }

    public int getTier() {
        return tier;
    }

    public int getScanDepth() {
        return scanDepth;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Tier " + tier + " Probe Sonde").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("Scan Depth: " + scanDepth + " blocks below surface").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.literal("Single-use: consumed upon launch").withStyle(ChatFormatting.YELLOW));
    }
}
