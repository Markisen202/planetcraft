package com.mark.planetcraft.planet;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Persists generated planet dimensions and scanned planet telemetry (including
 * highest probe sonde depth achieved per planet).
 */
public class PlanetSavedData extends SavedData {
    private static final String DATA_NAME = "planetcraft_planets";
    private final Set<Long> discoveredPlanets = new LinkedHashSet<>();
    private final Map<Long, Integer> scannedPlanets = new LinkedHashMap<>();

    /** Planets a T4 harvester consumed. They never come back. */
    private final Set<Long> destroyedPlanets = new LinkedHashSet<>();

    public static PlanetSavedData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(PlanetSavedData::new, PlanetSavedData::load),
                DATA_NAME
        );
    }

    public PlanetSavedData() {
    }

    public static PlanetSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        PlanetSavedData data = new PlanetSavedData();
        long[] ids = tag.getLongArray("DiscoveredPlanets");
        for (long id : ids) {
            data.discoveredPlanets.add(id);
        }
        for (long id : tag.getLongArray("DestroyedPlanets")) {
            data.destroyedPlanets.add(id);
        }
        ListTag scannedList = tag.getList("ScannedPlanets", Tag.TAG_COMPOUND);
        for (int i = 0; i < scannedList.size(); i++) {
            CompoundTag entry = scannedList.getCompound(i);
            data.scannedPlanets.put(entry.getLong("Id"), entry.getInt("Depth"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLongArray("DiscoveredPlanets", discoveredPlanets.stream().mapToLong(Long::longValue).toArray());
        tag.putLongArray("DestroyedPlanets", destroyedPlanets.stream().mapToLong(Long::longValue).toArray());
        ListTag scannedList = new ListTag();
        for (Map.Entry<Long, Integer> e : scannedPlanets.entrySet()) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Id", e.getKey());
            entry.putInt("Depth", e.getValue());
            scannedList.add(entry);
        }
        tag.put("ScannedPlanets", scannedList);
        return tag;
    }

    public boolean addPlanet(long planetId) {
        if (!isDestroyed(planetId) && discoveredPlanets.add(planetId)) {
            setDirty();
            return true;
        }
        return false;
    }

    public void recordScan(long planetId, int probeDepth) {
        int existing = scannedPlanets.getOrDefault(planetId, -1);
        if (!isDestroyed(planetId) && probeDepth > existing) {
            scannedPlanets.put(planetId, probeDepth);
            setDirty();
        }
    }

    public boolean isDestroyed(long planetId) {
        return destroyedPlanets.contains(planetId);
    }

    public void destroy(long planetId) {
        destroyedPlanets.add(planetId);
        discoveredPlanets.remove(planetId);
        scannedPlanets.remove(planetId);
        setDirty();
    }

    public Set<Long> getDestroyedPlanets() {
        return Collections.unmodifiableSet(destroyedPlanets);
    }

    public Set<Long> getDiscoveredPlanets() {
        return Collections.unmodifiableSet(discoveredPlanets);
    }

    public Map<Long, Integer> getScannedPlanets() {
        return Collections.unmodifiableMap(scannedPlanets);
    }
}
