package com.mark.planetcraft.item;

import com.mark.planetcraft.planet.PlanetConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.util.List;
import java.util.OptionalLong;

/**
 * Stores a scanned planet's ID (or Overworld return) to program a Dedicated Warp Pad.
 */
public class PlanetDataCardItem extends Item {
    private static final String TAG_PLANET_ID = "PlanetId";
    private static final String TAG_PLANET_NAME = "PlanetName";
    private static final String TAG_OVERWORLD = "IsOverworld";

    public PlanetDataCardItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static void setTargetPlanet(ItemStack stack, PlanetConfig config) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putLong(TAG_PLANET_ID, config.planetId());
            tag.putString(TAG_PLANET_NAME, config.name());
            tag.putBoolean(TAG_OVERWORLD, false);
        });
    }

    public static void setOverworld(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.remove(TAG_PLANET_ID);
            tag.putString(TAG_PLANET_NAME, "Overworld (Home)");
            tag.putBoolean(TAG_OVERWORLD, true);
        });
    }

    public static boolean isOverworld(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(TAG_OVERWORLD);
    }

    public static OptionalLong getPlanetId(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return OptionalLong.empty();
        CompoundTag tag = data.copyTag();
        return tag.contains(TAG_PLANET_ID) ? OptionalLong.of(tag.getLong(TAG_PLANET_ID)) : OptionalLong.empty();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.copyTag().contains(TAG_PLANET_NAME)) {
            tooltip.add(Component.literal("Empty — click a planet in the Launch Pad map").withStyle(ChatFormatting.GRAY));
            return;
        }
        CompoundTag tag = data.copyTag();
        tooltip.add(Component.literal("Target: " + tag.getString(TAG_PLANET_NAME)).withStyle(ChatFormatting.AQUA));
        if (tag.contains(TAG_PLANET_ID)) {
            tooltip.add(Component.literal("Use on a Warp Pad to bind destination").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
