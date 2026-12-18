package com.mark.planetcraft.item;

import com.mark.planetcraft.PlanetCraftMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.lang.reflect.Method;
import java.util.List;

/**
 * Upgradeable Space Suit armor. Full suit + Oxygen/Thermal/Gravity/Radiation upgrades
 * protect against planetary hazards.
 * Mekanism's MekaSuit satisfies Oxygen, Thermal, and Gravity by default, and satisfies
 * Radiation when Mekanism's Radiation Shielding Unit is installed on its pieces.
 */
public class SpaceSuitItem extends ArmorItem {
    public static final String TAG_OXYGEN = "HasOxygen";
    public static final String TAG_THERMAL = "HasThermal";
    public static final String TAG_GRAVITY_T1 = "HasGravityT1";
    public static final String TAG_GRAVITY_T2 = "HasGravityT2";
    public static final String TAG_RADIATION = "HasRadiation";
    /** Set on the chestplate while it is worn with the rest of the suit and a radiation module. */
    private static final String TAG_SEALED = "RadiationSealed";

    private static boolean mekReflectInit = false;
    private static Object mekModuleHelper = null;
    private static Object mekRadiationModule = null;
    private static Method mekIsEnabledMethod = null;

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

    private static boolean hasMekaRadiationUnit(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!mekReflectInit) {
            mekReflectInit = true;
            try {
                Class<?> helperClass = Class.forName("mekanism.api.gear.IModuleHelper");
                mekModuleHelper = helperClass.getField("INSTANCE").get(null);
                Class<?> modulesClass = Class.forName("mekanism.common.registries.MekanismModules");
                mekRadiationModule = modulesClass.getField("RADIATION_SHIELDING_UNIT").get(null);
                mekIsEnabledMethod = helperClass.getMethod("isEnabled", ItemStack.class, Holder.class);
            } catch (Throwable e) {
                PlanetCraftMod.LOGGER.debug("Mekanism module API unavailable", e);
                mekModuleHelper = null;
                mekRadiationModule = null;
                mekIsEnabledMethod = null;
            }
        }
        if (mekModuleHelper == null || mekRadiationModule == null || mekIsEnabledMethod == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(mekIsEnabledMethod.invoke(mekModuleHelper, stack, mekRadiationModule));
        } catch (Throwable e) {
            PlanetCraftMod.LOGGER.warn("Could not query MekaSuit radiation shielding", e);
            return false;
        }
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

    public static boolean hasGravityProtection(Player player, int requiredTier) {
        if (isWearingMekaSuit(player)) return true;
        if (!isWearingFullSpaceSuit(player)) return false;
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (requiredTier >= 2) {
            return hasUpgrade(chest, TAG_GRAVITY_T2);
        }
        return hasUpgrade(chest, TAG_GRAVITY_T1) || hasUpgrade(chest, TAG_GRAVITY_T2);
    }

    /**
     * Mekanism asks each armor stack on its own how much it shields, so the chestplate has to
     * remember whether the whole suit is on.
     */
    public static void updateSeal(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!(chest.getItem() instanceof SpaceSuitItem)) return;
        boolean sealed = isWearingFullSpaceSuit(player) && hasUpgrade(chest, TAG_RADIATION);
        if (sealed != hasUpgrade(chest, TAG_SEALED)) {
            setUpgrade(chest, TAG_SEALED, sealed);
        }
    }

    /** Share of radiation this stack keeps out, for Mekanism's shielding capability. */
    public static double radiationShielding(ItemStack stack) {
        return hasUpgrade(stack, TAG_SEALED) ? 1.0 : 0.0;
    }

    public static boolean hasRadiationProtection(Player player) {
        if (isWearingMekaSuit(player)) {
            return hasMekaRadiationUnit(player.getItemBySlot(EquipmentSlot.HEAD))
                    && hasMekaRadiationUnit(player.getItemBySlot(EquipmentSlot.CHEST))
                    && hasMekaRadiationUnit(player.getItemBySlot(EquipmentSlot.LEGS))
                    && hasMekaRadiationUnit(player.getItemBySlot(EquipmentSlot.FEET));
        }
        if (!isWearingFullSpaceSuit(player)) return false;
        return hasUpgrade(player.getItemBySlot(EquipmentSlot.CHEST), TAG_RADIATION);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (this.getType() == Type.CHESTPLATE) {
            boolean oxy = hasUpgrade(stack, TAG_OXYGEN);
            boolean therm = hasUpgrade(stack, TAG_THERMAL);
            boolean gravT2 = hasUpgrade(stack, TAG_GRAVITY_T2);
            boolean gravT1 = hasUpgrade(stack, TAG_GRAVITY_T1);
            boolean rad = hasUpgrade(stack, TAG_RADIATION);

            tooltip.add(Component.literal("Oxygen Module: " + (oxy ? "Installed" : "Missing"))
                    .withStyle(oxy ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
            tooltip.add(Component.literal("Thermal Regulator: " + (therm ? "Installed" : "Missing"))
                    .withStyle(therm ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
            String gravStatus = gravT2 ? "Tier 2 (T3 & T4)" : (gravT1 ? "Tier 1 (T3 Only)" : "Missing");
            tooltip.add(Component.literal("Gravity Stabilizer: " + gravStatus)
                    .withStyle(gravT2 ? ChatFormatting.LIGHT_PURPLE : (gravT1 ? ChatFormatting.BLUE : ChatFormatting.DARK_GRAY)));
            tooltip.add(Component.literal("Radiation Shielding: " + (rad ? "Installed" : "Missing"))
                    .withStyle(rad ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.literal("Wear full Space Suit for planetary life support").withStyle(ChatFormatting.GRAY));
        }
    }
}
