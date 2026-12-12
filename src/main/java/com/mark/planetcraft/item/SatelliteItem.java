package com.mark.planetcraft.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.List;

/**
 * Tiered Scanner Satellite (T1-T4 matching Mekanism energy tiers).
 * Stored FE determines effective scan range up to the tier's max range.
 */
public class SatelliteItem extends Item {
    private static final String TAG_ENERGY = "Energy";

    private final int tier;
    private final int maxEnergy;
    private final int maxRangeLy;

    public SatelliteItem(int tier, Properties properties) {
        super(properties.stacksTo(1));
        this.tier = tier;
        this.maxEnergy = switch (tier) {
            case 1 -> 4_000_000;
            case 2 -> 16_000_000;
            case 3 -> 64_000_000;
            default -> 256_000_000;
        };
        // Tier 1 = 600 LY, each higher tier doubles the scan range
        this.maxRangeLy = 600 * (1 << (tier - 1));
    }

    public int getTier() {
        return tier;
    }

    public int getMaxEnergy() {
        return maxEnergy;
    }

    public int getMaxRangeLy() {
        return maxRangeLy;
    }

    public static int getEnergy(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return 0;
        return data.copyTag().getInt(TAG_ENERGY);
    }

    public static void setEnergy(ItemStack stack, int energy) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(TAG_ENERGY, Math.max(0, energy)));
    }

    public int getAvailableRangeLy(ItemStack stack) {
        int stored = getEnergy(stack);
        if (stored <= 0) return 0;
        return (int) Math.floor((double) maxRangeLy * ((double) stored / (double) maxEnergy));
    }

    public IEnergyStorage createEnergyStorage(ItemStack stack) {
        return new IEnergyStorage() {
            @Override
            public int receiveEnergy(int toReceive, boolean simulate) {
                int current = getEnergy(stack);
                int accepted = Math.min(maxEnergy - current, Math.min(toReceive, maxEnergy / 20));
                if (!simulate && accepted > 0) {
                    setEnergy(stack, current + accepted);
                }
                return accepted;
            }

            @Override
            public int extractEnergy(int toExtract, boolean simulate) {
                int current = getEnergy(stack);
                int extracted = Math.min(current, toExtract);
                if (!simulate && extracted > 0) {
                    setEnergy(stack, current - extracted);
                }
                return extracted;
            }

            @Override public int getEnergyStored() { return getEnergy(stack); }
            @Override public int getMaxEnergyStored() { return maxEnergy; }
            @Override public boolean canExtract() { return true; }
            @Override public boolean canReceive() { return true; }
        };
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0f * getEnergy(stack) / (float) maxEnergy);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x38BDF8;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int stored = getEnergy(stack);
        int range = getAvailableRangeLy(stack);
        tooltip.add(Component.literal(String.format("Tier %d | Charge: %,d / %,d FE", tier, stored, maxEnergy))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal(String.format("Available Range: %,d / %,d LY", range, maxRangeLy))
                .withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.literal("Reveals gas composition & surface material").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("Single-use: consumed upon launch").withStyle(ChatFormatting.YELLOW));
    }
}
