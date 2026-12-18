package com.mark.planetcraft.block;

import appeng.api.stacks.AEItemKey;
import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.harvest.HarvesterType;
import com.mark.planetcraft.item.HarvesterItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Dock of one harvester: holds it, tracks its flight and keeps what it brought back. */
public class HarvesterLauncherBlockEntity extends BlockEntity {
    public static final int TICKS_PER_LY = 20; // one second of flight per light-year

    private ItemStack harvester = ItemStack.EMPTY;
    private int flightTicks;
    private int flightDuration;
    private long target;
    private int chunksLeft; // of a square still being collected
    // Chunks of it being calculated in the background; not saved, they can be calculated again
    private final Map<Long, CompletableFuture<BlockState[]>> computing = new HashMap<>();
    private final Map<AEItemKey, Long> cargo = new LinkedHashMap<>();

    public static final int DEVOUR_TICKS = 10 * 60 * 20;
    private boolean devouring; // a T4 harvester is inside its black hole
    private boolean surveyed; // the planet's contents are counted and the planet is gone
    private long devourStart; // game time, for the animation
    private boolean planetCargo; // the cargo is a planet's: too much to insert with AE power
    private final Map<AEItemKey, Long> pending = new LinkedHashMap<>(); // of the planet, not yet cargo
    private CompletableFuture<Map<AEItemKey, Long>> survey; // not saved, it can be run again

    public HarvesterLauncherBlockEntity(BlockPos pos, BlockState state) {
        super(PlanetCraftMod.HARVESTER_LAUNCHER_BE.get(), pos, state);
    }

    public ItemStack getHarvester() { return harvester; }
    public boolean isFlying() { return flightTicks > 0; }
    public int getFlightTicks() { return flightTicks; }
    public int getFlightDuration() { return flightDuration; }
    public long getTarget() { return target; }
    public int getChunksLeft() { return chunksLeft; }
    public Map<Long, CompletableFuture<BlockState[]>> getComputing() { return computing; }

    public void setChunksLeft(int chunks) {
        chunksLeft = chunks;
        if (chunks == 0) computing.clear();
        setChanged();
    }
    public Map<AEItemKey, Long> getCargo() { return cargo; }

    public void dock(ItemStack stack) {
        harvester = stack;
        changed();
    }

    public ItemStack undock() {
        ItemStack stack = harvester;
        harvester = ItemStack.EMPTY;
        changed();
        return stack;
    }

    public void launch(long planetId, int durationTicks) {
        target = planetId;
        flightDuration = durationTicks;
        flightTicks = flightDuration;
        level.playSound(null, worldPosition, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 1.0f, 0.8f);
        changed();
    }

    public boolean isDevouring() { return devouring && flightTicks > 0; }
    public boolean isSurveyed() { return surveyed; }
    public boolean hasPlanetCargo() { return planetCargo; }
    public void clearPlanetCargo() { planetCargo = false; }
    public long getDevourStart() { return devourStart; }
    public CompletableFuture<Map<AEItemKey, Long>> getSurvey() { return survey; }
    public void setSurvey(CompletableFuture<Map<AEItemKey, Long>> value) { survey = value; }

    /** The harvester goes into its black hole, above the launcher, to take a whole planet. */
    public void devour(long planetId) {
        devouring = true;
        surveyed = false;
        survey = null;
        planetCargo = true;
        devourStart = level.getGameTime();
        target = planetId;
        flightDuration = DEVOUR_TICKS;
        flightTicks = DEVOUR_TICKS;
        level.playSound(null, worldPosition, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 1.0f, 0.6f);
        changed();
    }

    /** The survey is in: from now on the planet exists only as this. */
    public void surveyed(Map<AEItemKey, Long> contents) {
        surveyed = true;
        survey = null;
        pending.putAll(contents);
        setChanged();
    }

    /** Moves an even share of what is pending into the cargo, everything at the end. */
    public void release(int ticks) {
        double share = flightTicks <= 0 ? 1 : Math.min(1.0, (double) ticks / (flightTicks + ticks));
        Iterator<Map.Entry<AEItemKey, Long>> it = pending.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<AEItemKey, Long> entry = it.next();
            long amount = Math.min(entry.getValue(), (long) Math.ceil(entry.getValue() * share));
            cargo.merge(entry.getKey(), amount, Long::sum);
            if (amount >= entry.getValue()) it.remove();
            else entry.setValue(entry.getValue() - amount);
        }
        setChanged();
    }

    public void finishDevouring() {
        devouring = false;
        changed();
    }

    /** Whether breaking the launcher must keep something in the dropped item. */
    public boolean holdsItems() {
        return !cargo.isEmpty() || !pending.isEmpty();
    }

    /** Advances the flight; true on the tick the harvester arrives back. */
    public boolean tickFlight() {
        if (flightTicks <= 0) return false;
        flightTicks--;
        setChanged();
        if (flightTicks > 0) return false;
        level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.8f, 1.6f);
        changed();
        return true;
    }

    /** Saves and shows or hides the docked harvester on the block model. */
    public void changed() {
        setChanged();
        boolean docked = !harvester.isEmpty() && !isFlying();
        BlockState state = getBlockState();
        BlockState shown = state.setValue(HarvesterLauncherBlock.DOCKED, docked)
                .setValue(HarvesterLauncherBlock.MODEL, docked ? HarvesterItem.typeOf(harvester) : HarvesterType.T1);
        if (level != null) {
            if (shown != state) level.setBlock(worldPosition, shown, 3);
            level.sendBlockUpdated(worldPosition, state, shown, 3); // for the animation
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!harvester.isEmpty()) tag.put("Harvester", harvester.save(registries));
        tag.putInt("FlightTicks", flightTicks);
        tag.putInt("FlightDuration", flightDuration);
        tag.putLong("Target", target);
        tag.putInt("ChunksLeft", chunksLeft);
        tag.putBoolean("Devouring", devouring);
        tag.putBoolean("Surveyed", surveyed);
        tag.putLong("DevourStart", devourStart);
        tag.putBoolean("PlanetCargo", planetCargo);
        tag.put("Cargo", items(cargo, registries));
        tag.put("Pending", items(pending, registries));
    }

    /** What the dropped item keeps: the cargo, including what was still to come out of a planet. */
    public void saveCargo(CompoundTag tag, HolderLookup.Provider registries) {
        Map<AEItemKey, Long> all = new LinkedHashMap<>(cargo);
        pending.forEach((key, amount) -> all.merge(key, amount, Long::sum));
        tag.put("Cargo", items(all, registries));
        tag.putBoolean("PlanetCargo", planetCargo);
    }

    private static ListTag items(Map<AEItemKey, Long> items, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        items.forEach((key, amount) -> {
            CompoundTag entry = new CompoundTag();
            entry.put("Key", key.toTag(registries));
            entry.putLong("Amount", amount);
            list.add(entry);
        });
        return list;
    }

    private static void loadItems(Map<AEItemKey, Long> items, ListTag list, HolderLookup.Provider registries) {
        items.clear();
        for (Tag element : list) {
            CompoundTag entry = (CompoundTag) element;
            AEItemKey key = AEItemKey.fromTag(registries, entry.getCompound("Key"));
            if (key != null) items.put(key, entry.getLong("Amount"));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (!harvester.isEmpty()) tag.put("Harvester", harvester.save(registries));
        tag.putInt("FlightTicks", flightTicks);
        tag.putBoolean("Devouring", devouring);
        tag.putLong("DevourStart", devourStart);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        harvester = ItemStack.parseOptional(registries, tag.getCompound("Harvester"));
        flightTicks = tag.getInt("FlightTicks");
        flightDuration = tag.getInt("FlightDuration");
        target = tag.getLong("Target");
        chunksLeft = tag.getInt("ChunksLeft");
        devouring = tag.getBoolean("Devouring");
        surveyed = tag.getBoolean("Surveyed");
        devourStart = tag.getLong("DevourStart");
        planetCargo = tag.getBoolean("PlanetCargo");
        loadItems(cargo, tag.getList("Cargo", Tag.TAG_COMPOUND), registries);
        loadItems(pending, tag.getList("Pending", Tag.TAG_COMPOUND), registries);
    }
}
