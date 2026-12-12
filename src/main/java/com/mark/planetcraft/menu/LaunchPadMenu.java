package com.mark.planetcraft.menu;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.block.LaunchPadBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Container menu for the Launch Pad: 3 machine slots (Satellite, Probe Sonde, Data Card)
 * plus player inventory and synced FE/range telemetry.
 */
public class LaunchPadMenu extends AbstractContainerMenu {
    private final BlockPos blockPos;
    private final ContainerData data;

    public LaunchPadMenu(int containerId, Inventory playerInv, FriendlyByteBuf extraData) {
        this(containerId, playerInv, extraData.readBlockPos(), new ItemStackHandler(3), new SimpleContainerData(6));
    }

    public LaunchPadMenu(int containerId, Inventory playerInv, LaunchPadBlockEntity be, ContainerData data) {
        this(containerId, playerInv, be.getBlockPos(), be.getInventory(), data);
    }

    private LaunchPadMenu(int containerId, Inventory playerInv, BlockPos pos, IItemHandler handler, ContainerData data) {
        super(PlanetCraftMod.LAUNCH_PAD_MENU.get(), containerId);
        this.blockPos = pos;
        this.data = data;

        // 3 machine slots along the left column
        addSlot(new SlotItemHandler(handler, LaunchPadBlockEntity.SLOT_SATELLITE, 8, 22));
        addSlot(new SlotItemHandler(handler, LaunchPadBlockEntity.SLOT_PROBE, 8, 44));
        addSlot(new SlotItemHandler(handler, LaunchPadBlockEntity.SLOT_CARD, 8, 66));

        // Player inventory (shifted right/down to leave room for the Star Map)
        int invX = 60;
        int invY = 148;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInv, col + row * 9 + 9, invX + col * 18, invY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInv, col, invX + col * 18, invY + 58));
        }

        addDataSlots(data);
    }

    public BlockPos getBlockPos() { return blockPos; }
    public int getPadEnergy() { return data.get(0); }
    public int getPadMaxEnergy() { return Math.max(1, data.get(1)); }
    public int getSatEnergy() { return data.get(2); }
    public int getSatMaxEnergy() { return Math.max(1, data.get(3)); }
    public int getAvailableRangeLy() { return data.get(4); }
    public int getProbeDepth() { return data.get(5); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack ret = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            ret = stack.copy();
            if (index < 3) {
                if (!moveItemStackTo(stack, 3, 39, true)) return ItemStack.EMPTY;
            } else {
                if (!moveItemStackTo(stack, 0, 3, false)) return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return ret;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }
}
