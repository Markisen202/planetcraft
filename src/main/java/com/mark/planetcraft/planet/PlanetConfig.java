package com.mark.planetcraft.planet;

import net.minecraft.resources.ResourceLocation;

import java.util.Random;

/**
 * Deterministic planet configuration derived from (worldSeed, planetId).
 * Maps planetId <-> 2D galaxy coordinates (gx, gz) around Overworld (0, 0),
 * with bounded planet size between 1,000x1,000 and 64,000x64,000 blocks.
 */
public record PlanetConfig(
        long planetId,
        long planetSeed,
        String name,
        int gx,
        int gz,
        int distanceLy,
        int sizeBlocks,
        int halfSize,
        PlanetArchetype archetype,
        float gravity,
        int temperatureC,
        int baseHeight,
        int amplitude,
        double frequency,
        int seaLevel,
        float oreMultiplier
) {
    public static final int MIN_SIZE = 1_000;
    public static final int MAX_SIZE = 64_000;

    private static final String[] PREFIXES = {
            "Kepler", "Vaelor", "Pyros", "Cryon", "Aether", "Nyx", "Solara", "Kaelen",
            "Zorath", "Thalassa", "Draconis", "Vesper", "Helios", "Obsidia", "Ferrum", "Crysta"
    };
    private static final String[] SUFFIXES = {
            "Prime", "II", "IV", "VII", "IX", "b", "c", "Alpha", "Majoris", "Minor", "X", "Omega"
    };

    /**
     * Maps any 2D sector (gx, gz) != (0,0) to a unique positive planetId.
     */
    public static long idFromSector(int gx, int gz) {
        long ux = Integer.toUnsignedLong(gx) & 0xFFFFFFFFL;
        long uz = Integer.toUnsignedLong(gz) & 0xFFFFFFFFL;
        return (ux << 32) | uz;
    }

    public static int sectorXFromId(long planetId) {
        return (int) (planetId >>> 32);
    }

    public static int sectorZFromId(long planetId) {
        return (int) (planetId & 0xFFFFFFFFL);
    }

    public static PlanetConfig fromSector(long worldSeed, int gx, int gz) {
        return fromWorldSeed(worldSeed, idFromSector(gx, gz));
    }

    public static PlanetConfig fromWorldSeed(long worldSeed, long planetId) {
        int gx = sectorXFromId(planetId);
        int gz = sectorZFromId(planetId);
        // Backwards compatibility if small sequential IDs were passed directly
        if (gx == 0 && gz == 0) {
            gx = 1;
            gz = 0;
            planetId = idFromSector(gx, gz);
        }

        long planetSeed = PlanetNoise.mix64(worldSeed ^ PlanetNoise.mix64(planetId + 0x9e3779b97f4a7c15L));
        Random rng = new Random(planetSeed);

        double t = rng.nextDouble();
        int sizeBlocks = (int) Math.round(MIN_SIZE * Math.pow((double) MAX_SIZE / MIN_SIZE, t));
        sizeBlocks = Math.max(MIN_SIZE, Math.min(MAX_SIZE, ((sizeBlocks + 50) / 100) * 100));
        int halfSize = sizeBlocks / 2;

        PlanetArchetype[] archetypes = PlanetArchetype.values();
        PlanetArchetype archetype = archetypes[rng.nextInt(archetypes.length)];

        float gravity = 0.35f + rng.nextFloat() * 1.10f;
        gravity = Math.round(gravity * 100f) / 100f;

        int tempOffset = rng.nextInt(31) - 15;
        int temperatureC = archetype.baseTemperatureC() + tempOffset;

        int baseHeight = 52 + rng.nextInt(34);
        int amplitude = 14 + rng.nextInt(28);
        double frequency = 0.008 + rng.nextDouble() * 0.016;
        int seaLevel = baseHeight - 6 + rng.nextInt(10);
        float oreMultiplier = 1.5f + rng.nextFloat() * 2.5f;
        oreMultiplier = Math.round(oreMultiplier * 10f) / 10f;

        int distanceLy = Math.max(100, (int) Math.round(Math.hypot(gx, gz) * 120.0));
        String name = PREFIXES[rng.nextInt(PREFIXES.length)] + "-" + (10 + rng.nextInt(990)) + " " + SUFFIXES[rng.nextInt(SUFFIXES.length)];

        return new PlanetConfig(
                planetId,
                planetSeed,
                name,
                gx,
                gz,
                distanceLy,
                sizeBlocks,
                halfSize,
                archetype,
                gravity,
                temperatureC,
                baseHeight,
                amplitude,
                frequency,
                seaLevel,
                oreMultiplier
        );
    }

    /**
     * FE required for a single warp based on distance in light-years.
     */
    public int warpEnergyCost() {
        return Math.max(10_000, distanceLy * 250);
    }

    public boolean isExtremeTemp() {
        return temperatureC > 50 || temperatureC < -15;
    }

    public ResourceLocation dimensionLocation() {
        return ResourceLocation.fromNamespaceAndPath("planetcraft", "planet_" + Long.toUnsignedString(planetId));
    }
}
