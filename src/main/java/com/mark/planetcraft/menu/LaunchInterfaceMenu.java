package com.mark.planetcraft.menu;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.block.HarvesterStatus;
import com.mark.planetcraft.block.LaunchInterfaceBlockEntity;
import com.mark.planetcraft.harvest.HarvesterType;
import com.mark.planetcraft.item.PlanetDataCardItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

import javax.annotation.Nullable;

public class LaunchInterfaceMenu extends MachineMenu {
    public static final int BUTTON_TOGGLE = 0;

    private final ContainerData data;
    @Nullable
    private final LaunchInterfaceBlockEntity blockEntity;

    public LaunchInterfaceMenu(int containerId, Inventory playerInv, FriendlyByteBuf extra) {
        this(containerId, playerInv, extra.readBlockPos(), new ItemStackHandler(2), new SimpleContainerData(13), null);
    }

    public LaunchInterfaceMenu(int containerId, Inventory playerInv, LaunchInterfaceBlockEntity be, ContainerData data) {
        this(containerId, playerInv, be.getBlockPos(), be.getInventory(), data, be);
    }

    private LaunchInterfaceMenu(int containerId, Inventory playerInv, BlockPos pos, IItemHandlerModifiable inventory,
                                ContainerData data, @Nullable LaunchInterfaceBlockEntity be) {
        super(PlanetCraftMod.LAUNCH_INTERFACE_MENU.get(), containerId, pos);
        this.data = data;
        this.blockEntity = be;
        addSlot(new SlotItemHandler(inventory, LaunchInterfaceBlockEntity.SLOT_CARD, 8, 28) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof PlanetDataCardItem;
            }
        });
        addSlot(new SlotItemHandler(inventory, LaunchInterfaceBlockEntity.SLOT_FUEL, 8, 52) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(HarvesterType.URANIUM);
            }
        });
        addPlayerSlots(playerInv);
        addDataSlots(data);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BUTTON_TOGGLE || blockEntity == null) return false;
        blockEntity.pressButton();
        return true;
    }

    public HarvesterStatus status() { return HarvesterStatus.values()[data.get(0)]; }
    public int progress() { return data.get(1); }
    public int secondsLeft() { return data.get(6); }
    public boolean running() { return data.get(2) != 0; }
    public int cargoItems() { return (data.get(3) & 0x7FFF) | ((data.get(8) & 0x7FFF) << 15); }
    public int fuelNeeded() { return (data.get(9) & 0x7FFF) | ((data.get(10) & 0x7FFF) << 15); }
    public int fuelStored() { return (data.get(11) & 0x7FFF) | ((data.get(12) & 0x7FFF) << 15); }
    @Nullable
    public HarvesterType harvester() { return data.get(7) == 0 ? null : HarvesterType.values()[data.get(7) - 1]; }
    public int minedColumns() { return (data.get(4) & 0x7FFF) | ((data.get(5) & 0x7FFF) << 15); }
}
