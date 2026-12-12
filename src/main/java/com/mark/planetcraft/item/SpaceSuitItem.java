package com.mark.planetcraft.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

/**
 * Upgradeable Space Suit armor. Full suit + Oxygen/Thermal upgrades protect
 * against non-breathable and extreme-temperature planets.
 * Mekanism's MekaSuit automatically satisfies all Space Suit requirements.
 */
public class SpaceSuitItem extends ArmorItem {
    public static final String TAG_OXYGEN = "HasOxygen";
    public static final String TAG_THERMAL = "HasThermal";

    public SpaceSuitItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties.stacksTo(1));
    }

    public static boolean hasUpgrade(ItemStack stack, String tagKey) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(tagKey);
    }

    public static void setUpgrade(ItemStack stack, String tagKey, boolean value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(tagKey, value));
    }

    public static boolean isWearingFullSpaceSuit(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof SpaceSuitItem
                && player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof SpaceSuitItem
                && player.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof SpaceSuitItem
                && player.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof SpaceSuitItem;
    }

    public static boolean isWearingMekaSuit(Player player) {
        return isMekaPiece(player.getItemBySlot(EquipmentSlot.HEAD), "mekasuit_helmet")
                && isMekaPiece(player.getItemBySlot(EquipmentSlot.CHEST), "mekasuit_bodyarmor")
                && isMekaPiece(player.getItemBySlot(EquipmentSlot.LEGS), "mekasuit_pants")
                && isMekaPiece(player.getItemBySlot(EquipmentSlot.FEET), "mekasuit_boots");
    }

    private static boolean isMekaPiece(ItemStack stack, String path) {
        if (stack.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("mekanism") && id.getPath().equals(path);
    }

    public static boolean hasOxygenProtection(Player player) {
        if (isWearingMekaSuit(player)) return true;
        if (!isWearingFullSpaceSuit(player)) return false;
        return hasUpgrade(player.getItemBySlot(EquipmentSlot.CHEST), TAG_OXYGEN);
    }

    public static boolean hasThermalProtection(Player player) {
        if (isWearingMekaSuit(player)) return true;
        if (!isWearingFullSpaceSuit(player)) return false;
        return hasUpgrade(player.getItemBySlot(EquipmentSlot.CHEST), TAG_THERMAL);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (this.getType() == Type.CHESTPLATE) {
            boolean oxy = hasUpgrade(stack, TAG_OXYGEN);
            boolean therm = hasUpgrade(stack, TAG_THERMAL);
            tooltip.add(Component.literal("Oxygen Module: " + (oxy ? "Installed" : "Missing"))
                    .withStyle(oxy ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
            tooltip.add(Component.literal("Thermal Regulator: " + (therm ? "Installed" : "Missing"))
                    .withStyle(therm ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.literal("Wear full Space Suit for planetary life support").withStyle(ChatFormatting.GRAY));
        }
    }
}
