package com.mark.planetcraft.item;

import com.mark.planetcraft.harvest.HarvesterType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;

import javax.annotation.Nullable;

/** A planetary harvester. Its cooldown stays on the item, so moving it does not reset it. */
public class HarvesterItem extends BlockItem {
    private static final String COOLDOWN_UNTIL = "CooldownUntil";

    private final HarvesterType type;

    public HarvesterItem(Block block, HarvesterType type, Properties properties) {
        super(block, properties);
        this.type = type;
    }

    @Nullable
    public static HarvesterType typeOf(ItemStack stack) {
        return stack.getItem() instanceof HarvesterItem harvester ? harvester.type : null;
    }

    public static void startCooldown(ItemStack stack, long gameTime) {
        HarvesterType type = typeOf(stack);
        if (type == null || type.cooldownTicks() == 0) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putLong(COOLDOWN_UNTIL, gameTime + type.cooldownTicks()));
    }

    /** Ticks until this harvester may fly again. */
    public static int cooldownLeft(ItemStack stack, long gameTime) {
        HarvesterType type = typeOf(stack);
        if (type == null || type.cooldownTicks() == 0) return 0;
        long until = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getLong(COOLDOWN_UNTIL);
        // Capped, in case the item came from a world with a later clock
        return (int) Math.max(0, Math.min(type.cooldownTicks(), until - gameTime));
    }
}
