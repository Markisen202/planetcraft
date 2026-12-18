package com.mark.planetcraft.block;

import appeng.api.stacks.AEItemKey;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.menu.StorageRackMenu;
import com.mark.planetcraft.storage.CellStorage;
import com.mark.planetcraft.storage.PlanetCells;
import com.mark.planetcraft.storage.PlanetStorageData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.Nullable;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The rack's own share of its ME network's planetary storage. The cells only set how much it
 * holds; AE2 adds the racks of one network together. A broken rack keeps its cells and its share
 * in the item. Without power the rack shows and takes nothing.
 */
public class StorageRackBlockEntity extends NetworkBlockEntity implements IStorageProvider, MenuProvider {
    public static final int SLOTS = 9;
    private static final String TAG_STORE = "PlanetStoreId";
    /** How many items a rack item holds, only for its tooltip. */
    static final String TAG_AMOUNT = "PlanetStoredAmount";
    private static final double IDLE_POWER = 2.0;
    private static final double POWER_PER_CELL = 50.0;
    /** Which rack serves each store, so a copied rack item never counts its contents twice. */
    private static final Map<UUID, StorageRackBlockEntity> CLAIMS = new HashMap<>();

    private static final BigInteger LONG_LIMIT = BigInteger.valueOf(Long.MAX_VALUE);

    private UUID storeId = UUID.randomUUID();

    private final ItemStackHandler cells = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return PlanetCells.isUsable(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return canRemoveCell(slot) ? super.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            updatePower();
            if (level != null && !level.isClientSide()) {
                spill();
                IStorageProvider.requestUpdate(mainNode);
                cleanCells();
            }
        }
    };

    public StorageRackBlockEntity(BlockPos pos, BlockState state) {
        super(PlanetCraftMod.STORAGE_RACK_BE.get(), pos, state);
        mainNode.addService(IStorageProvider.class, this);
    }

    public ItemStackHandler getCells() {
        return cells;
    }

    private void updatePower() {
        int count = 0;
        for (int slot = 0; slot < SLOTS; slot++) {
            if (PlanetCells.isUsable(cells.getStackInSlot(slot))) count++;
        }
        mainNode.setIdlePowerUsage(IDLE_POWER + POWER_PER_CELL * count);
    }

    @Override
    protected void onNodeStateChanged() {
        if (level != null && !level.isClientSide()) IStorageProvider.requestUpdate(mainNode);
    }

    private BigInteger capacity() {
        BigInteger total = BigInteger.ZERO;
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = cells.getStackInSlot(slot);
            if (PlanetCells.isUsable(stack)) total = total.add(PlanetCells.capacity(stack));
        }
        return total;
    }

    private boolean claim() {
        StorageRackBlockEntity owner = CLAIMS.get(storeId);
        if (owner != null && owner != this && !owner.isRemoved()) return false;
        CLAIMS.put(storeId, this);
        return true;
    }

    /** This rack's storage, or null while another rack serves the same store. */
    @Nullable
    private CellStorage storage() {
        if (level == null || level.getServer() == null || !claim()) return null;
        return new CellStorage(PlanetStorageData.get(level.getServer(), storeId), capacity());
    }

    /** Puts items in without going through the network, so no AE power is needed per item. */
    public long store(AEItemKey key, long amount) {
        CellStorage storage = mainNode.isActive() ? storage() : null;
        return storage == null ? 0 : storage.data().insert(key, amount, storage.capacity(), false);
    }

    /** Whether this rack could take anything at all. */
    public boolean hasCapacity() {
        return mainNode.isActive() && capacity().signum() > 0;
    }

    @Override
    public void mountInventories(IStorageMounts mounts) {
        if (!mainNode.isOnline()) return;
        CellStorage storage = storage();
        if (storage == null) return;
        takeOverCellContents(storage.data());
        // A rack without cells still hands out what it holds, it just takes nothing
        mounts.mount(storage);
    }

    /** Cells used to hold the items themselves; anything still on one moves into the rack. */
    private void takeOverCellContents(PlanetStorageData own) {
        for (int slot = 0; slot < SLOTS; slot++) {
            UUID id = PlanetCells.id(cells.getStackInSlot(slot));
            if (id != null) own.absorb(PlanetStorageData.get(level.getServer(), id));
        }
    }

    /** Cells carry nothing of the pool. Older versions wrote its total on them, which looked as if they did. */
    private void cleanCells() {
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = cells.getStackInSlot(slot);
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            if (data == null || !data.contains("PlanetStored")) continue;
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove("PlanetStored"));
            setChanged();
        }
    }

    /** All racks on this rack's network, powered or not. */
    private Set<StorageRackBlockEntity> networkRacks() {
        return mainNode.getNode() != null
                ? mainNode.getGrid().getMachines(StorageRackBlockEntity.class) : Set.of(this);
    }

    /** Stored items and capacity of the network's pool. */
    private BigInteger[] pool() {
        BigInteger stored = BigInteger.ZERO;
        BigInteger room = BigInteger.ZERO;
        for (StorageRackBlockEntity rack : networkRacks()) {
            CellStorage storage = rack.storage();
            if (storage == null) continue;
            stored = stored.add(storage.data().total());
            room = room.add(storage.capacity());
        }
        return new BigInteger[] {stored, room};
    }

    /** A cell stays in while the pool needs its room. */
    public boolean canRemoveCell(int slot) {
        ItemStack stack = cells.getStackInSlot(slot);
        if (!PlanetCells.isUsable(stack) || storage() == null) return true;
        BigInteger[] pool = pool();
        return pool[0].compareTo(pool[1].subtract(PlanetCells.capacity(stack))) <= 0;
    }

    /** Moves what no longer fits in this rack to the other racks of the network. */
    private void spill() {
        CellStorage own = storage();
        if (own == null) return;
        BigInteger over = own.data().total().subtract(own.capacity());
        for (StorageRackBlockEntity rack : networkRacks()) {
            if (over.signum() <= 0) return;
            CellStorage other = rack == this ? null : rack.storage();
            if (other == null) continue;
            BigInteger room = other.capacity().subtract(other.data().total());
            over = over.subtract(own.data().moveTo(other.data(), room.min(over)));
        }
    }

    public ContainerData getPoolData() {
        return new ContainerData() {
            private final long[] numbers = new long[2];
            private long updated = -1;

            @Override
            public int get(int index) {
                if (level.getGameTime() != updated) {
                    updated = level.getGameTime();
                    BigInteger[] pool = pool();
                    for (int i = 0; i < 2; i++) numbers[i] = pool[i].min(LONG_LIMIT).longValue();
                }
                if (index == 8) return mainNode.isActive() ? 1 : 0;
                // Container data travels as shorts: four of them per number
                return (int) (numbers[index / 4] >>> (index % 4 * 16)) & 0xFFFF;
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return 9;
            }
        };
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < SLOTS; slot++) {
            stacks.add(cells.getStackInSlot(slot).copy());
        }
        // A rack without cells and items carries nothing, so it still stacks
        if (stacks.stream().anyMatch(stack -> !stack.isEmpty())) {
            components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(stacks));
        }
        if (level == null || level.getServer() == null) return;
        BigInteger total = PlanetStorageData.get(level.getServer(), storeId).total();
        if (total.signum() > 0) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID(TAG_STORE, storeId);
            tag.putString(TAG_AMOUNT, String.format(Locale.ROOT, "%,d", total));
            components.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    protected void applyImplicitComponents(BlockEntity.DataComponentInput input) {
        super.applyImplicitComponents(input);
        CompoundTag tag = input.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.hasUUID(TAG_STORE)) storeId = tag.getUUID(TAG_STORE);
        NonNullList<ItemStack> stacks = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        input.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(stacks);
        for (int slot = 0; slot < SLOTS; slot++) {
            cells.setStackInSlot(slot, stacks.get(slot));
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("Cells");
        tag.remove(TAG_STORE);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StorageRackBlockEntity be) {
        if (level.getGameTime() % 20 == 0) be.cleanCells();
    }

    private void releaseClaims() {
        CLAIMS.values().removeIf(owner -> owner == this);
    }

    @Override
    public void setRemoved() {
        releaseClaims();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        releaseClaims();
        super.onChunkUnloaded();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Cells", cells.serializeNBT(registries));
        tag.putUUID(TAG_STORE, storeId);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cells.deserializeNBT(registries, tag.getCompound("Cells"));
        updatePower();
        if (tag.hasUUID(TAG_STORE)) storeId = tag.getUUID(TAG_STORE);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.planetcraft.planetary_storage_rack");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new StorageRackMenu(containerId, playerInv, this);
    }
}
