package com.mark.planetcraft.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Upgrade module installed directly into an equipped Space Suit Chestplate on right-click.
 */
public class SuitUpgradeItem extends Item {
    private final String upgradeTag;
    private final String label;

    public SuitUpgradeItem(String upgradeTag, String label, Properties properties) {
        super(properties.stacksTo(16));
        this.upgradeTag = upgradeTag;
        this.label = label;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack upgradeStack = player.getItemInHand(hand);
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);

        if (!(chest.getItem() instanceof SpaceSuitItem)) {
            if (!level.isClientSide()) {
                player.sendSystemMessage(Component.literal("Equip a Space Suit Chestplate first!").withStyle(ChatFormatting.RED));
            }
            return InteractionResultHolder.fail(upgradeStack);
        }

        if (SpaceSuitItem.hasUpgrade(chest, upgradeTag)
                || (SpaceSuitItem.TAG_GRAVITY_T1.equals(upgradeTag) && SpaceSuitItem.hasUpgrade(chest, SpaceSuitItem.TAG_GRAVITY_T2))) {
            if (!level.isClientSide()) {
                player.sendSystemMessage(Component.literal(label + " is already installed!").withStyle(ChatFormatting.YELLOW));
            }
            return InteractionResultHolder.fail(upgradeStack);
        }

        if (!level.isClientSide()) {
            SpaceSuitItem.setUpgrade(chest, upgradeTag, true);
            if (!player.getAbilities().instabuild) {
                upgradeStack.shrink(1);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.6f, 1.4f);
            player.sendSystemMessage(Component.literal("Installed " + label + " into Space Suit!").withStyle(ChatFormatting.GREEN));
        }

        return InteractionResultHolder.sidedSuccess(upgradeStack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Right-click while wearing Space Suit Chestplate to install").withStyle(ChatFormatting.AQUA));
    }
}
