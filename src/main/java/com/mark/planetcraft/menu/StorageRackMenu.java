package com.mark.planetcraft.menu;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.block.StorageRackBlockEntity;
import com.mark.planetcraft.storage.PlanetCells;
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
import java.util.function.IntPredicate;

public class StorageRackMenu extends MachineMenu {
    private final ContainerData pool;

    public StorageRackMenu(int containerId, Inventory playerInv, FriendlyByteBuf extra) {
        this(containerId, playerInv, extra.readBlockPos(), new ItemStackHandler(StorageRackBlockEntity.SLOTS),
                new SimpleContainerData(9), null);
    }

    public StorageRackMenu(int containerId, Inventory playerInv, StorageRackBlockEntity be) {
        this(containerId, playerInv, be.getBlockPos(), be.getCells(), be.getPoolData(), be::canRemoveCell);
    }

    private StorageRackMenu(int containerId, Inventory playerInv, BlockPos pos, IItemHandlerModifiable cells,
                            ContainerData pool, @Nullable IntPredicate canRemove) {
        super(PlanetCraftMod.STORAGE_RACK_MENU.get(), containerId, pos);
        for (int i = 0; i < StorageRackBlockEntity.SLOTS; i++) {
            addSlot(new SlotItemHandler(cells, i, 62 + (i % 3) * 18, 28 + (i / 3) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return PlanetCells.isUsable(stack);
                }

                @Override
                public boolean mayPickup(Player player) {
                    // The server asks the rack; the client goes by the synced pool
                    boolean free = canRemove != null ? canRemove.test(getSlotIndex())
                            : stored() <= capacity() - PlanetCells.capacity(getItem()).longValue();
                    return free && super.mayPickup(player);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        this.pool = pool;
        addPlayerSlots(playerInv);
        addDataSlots(pool);
    }

    /** Items in the network's pool. */
    public long stored() { return number(0); }
    /** How many the pool can take in total. */
    public long capacity() { return number(4); }

    /** Whether the rack has power and a channel. */
    public boolean online() { return pool.get(8) != 0; }

    private long number(int first) {
        long value = 0;
        for (int i = 0; i < 4; i++) {
            value |= (long) (pool.get(first + i) & 0xFFFF) << (i * 16);
        }
        return value;
    }
}
