package com.mark.planetcraft.harvest;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per planet: how many columns have been harvested (column by column, and in
 * whole chunks of the 16x16 squares), and which chunks have real blocks.
 * Read by the chunk generator on worker threads, so all fields are thread safe.
 */
public class PlanetHarvestData extends SavedData {
    private volatile long minedColumns;
    private volatile long squareSlots;
    private final Set<Long> generatedChunks = ConcurrentHashMap.newKeySet();

    public static PlanetHarvestData get(MinecraftServer server, long planetId) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(PlanetHarvestData::new, PlanetHarvestData::load),
                "planetcraft_harvest_" + Long.toUnsignedString(planetId));
    }

    private static PlanetHarvestData load(CompoundTag tag, HolderLookup.Provider registries) {
        PlanetHarvestData data = new PlanetHarvestData();
        data.minedColumns = tag.getLong("MinedColumns");
        data.squareSlots = tag.getLong("SquareSlots");
        for (long chunk : tag.getLongArray("GeneratedChunks")) {
            data.generatedChunks.add(chunk);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("MinedColumns", minedColumns);
        tag.putLong("SquareSlots", squareSlots);
        tag.putLongArray("GeneratedChunks", generatedChunks.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }

    public long minedColumns() { return minedColumns; }

    public void setMinedColumns(long columns) {
        minedColumns = columns;
        setDirty();
    }

    /** Chunk slots of the squares that are used up, see {@link HarvestPattern#squareSlot}. */
    public long squareSlots() { return squareSlots; }

    public void setSquareSlots(long slots) {
        squareSlots = slots;
        setDirty();
    }

    public boolean isGenerated(long chunk) { return generatedChunks.contains(chunk); }

    public void markGenerated(long chunk) {
        if (generatedChunks.add(chunk)) setDirty();
    }
}
