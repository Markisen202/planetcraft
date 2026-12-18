package com.mark.planetcraft.client;

import com.mark.planetcraft.planet.PlanetConfig;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Client-side cache of scanned planet telemetry synced from the server.
 */
public final class ClientPlanetCache {
    private static long worldSeed = 0L;
    private static final Map<Long, Integer> SCANNED_PLANETS = new LinkedHashMap<>();

    private ClientPlanetCache() {
    }

    public static void update(long seed, List<Long> ids, List<Integer> depths) {
        worldSeed = seed;
        SCANNED_PLANETS.clear();
        for (int i = 0; i < Math.min(ids.size(), depths.size()); i++) {
            SCANNED_PLANETS.put(ids.get(i), depths.get(i));
        }
    }

    public static long getWorldSeed() {
        return worldSeed;
    }

    public static Map<Long, Integer> getScannedPlanets() {
        return Collections.unmodifiableMap(SCANNED_PLANETS);
    }

    @Nullable
    public static Integer getProbeDepth(long planetId) {
        return SCANNED_PLANETS.get(planetId);
    }

    public static PlanetConfig getConfig(long planetId) {
        return PlanetConfig.fromWorldSeed(worldSeed, planetId);
    }
}
