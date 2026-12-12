package com.mark.planetcraft.menu;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.block.UniversalWarpPadBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * Menu for the Universal Warp Pad.
 */
public class UniversalWarpMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final ContainerData data;

    public UniversalWarpMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, extraData.readBlockPos(), new SimpleContainerData(2));
    }

    public UniversalWarpMenu(int containerId, Inventory playerInv, UniversalWarpPadBlockEntity be, ContainerData data) {
        this(containerId, playerInv, be.getBlockPos(), data);
    }

    private UniversalWarpMenu(int containerId, Inventory playerInv, BlockPos pos, ContainerData data) {
        super(PlanetCraftMod.UNIVERSAL_WARP_MENU.get(), containerId);
        this.blockPos = pos;
        this.data = data;
        addDataSlots(data);
    }

    public BlockPos getBlockPos() { return blockPos; }
    public int getEnergy() { return data.get(0); }
    public int getMaxEnergy() { return Math.max(1, data.get(1)); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }
}
