package com.mark.planetcraft.planet;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Random;

/**
 * Deterministic planet configuration derived from (worldSeed, planetId).
 * Maps planetId <-> 2D galaxy coordinates (gx, gz) around Overworld (0, 0),
 * with tiered planet sizes from <16k (T1) up to 256k x 256k (T4).
 */
public record PlanetConfig(
        long planetId,
        long planetSeed,
        String name,
        int gx,
        int gz,
        int distanceLy,
        int tier,
        int sizeBlocks,
        int halfSize,
        PlanetArchetype archetype,
        float gravity,
        int temperatureC,
        int baseHeight,
        int amplitude,
        double frequency,
        int seaLevel,
        float oreMultiplier,
        Block surfaceBlock,
        Block subsurfaceBlock,
        Block deepBlock,
        List<Block> primaryOres
) {
    public static final int MIN_SIZE = 1_000;
    public static final int MAX_SIZE = 256_000;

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

    private static final int[][] STARTER_CANDIDATES = {
            {3, 1}, {1, 3}, {-3, 1}, {-1, 3}, {-3, -1}, {-1, -3}, {3, -1}, {1, -3}
    };

    private static long guaranteedStarterSector(long worldSeed) {
        long h = PlanetNoise.mix64(worldSeed ^ 0x243F6A8885A308D3L);
        int[] c = STARTER_CANDIDATES[(int) Long.remainderUnsigned(h, STARTER_CANDIDATES.length)];
        return idFromSector(c[0], c[1]);
    }

    /**
     * Returns true if a planet exists at galaxy sector (gx, gz) for the given worldSeed.
     * Guarantees at least 1 planet within Tier 1 Satellite range (600 LY), while keeping
     * all other planets scarce using 6x6 macro-cells (~15% chance per cell).
     */
    public static boolean hasPlanetAt(long worldSeed, int gx, int gz) {
        if (Math.abs(gx) <= 2 && Math.abs(gz) <= 2) {
            return false;
        }
        if (idFromSector(gx, gz) == guaranteedStarterSector(worldSeed)) {
            return true;
        }
        int mx = Math.floorDiv(gx, 6);
        int mz = Math.floorDiv(gz, 6);
        // Keep the central macro-cell around (0,0) clear of extra random planets
        if (mx == 0 && mz == 0) {
            return false;
        }
        long h = PlanetNoise.mix64(worldSeed ^ PlanetNoise.mix64(idFromSector(mx, mz) + 0x517cc1b727220a95L));
        if (Long.remainderUnsigned(h, 100) >= 15) {
            return false;
        }
        int lx = (int) Long.remainderUnsigned(h >>> 8, 4);
        int lz = (int) Long.remainderUnsigned(h >>> 16, 4);
        return gx == mx * 6 + lx && gz == mz * 6 + lz;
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

        int distanceLy = Math.max(100, (int) Math.round(Math.hypot(gx, gz) * 120.0));

        // Guaranteed starter planet (or very close sectors < 500 LY) is always Tier 1
        int tier;
        if (planetId == guaranteedStarterSector(worldSeed) || distanceLy < 500) {
            tier = 1;
        } else {
            int tierRoll = rng.nextInt(100);
            if (tierRoll < 35) {
                tier = 1;
            } else if (tierRoll < 65) {
                tier = 2;
            } else if (tierRoll < 87) {
                tier = 3;
            } else {
                tier = 4;
            }
        }

        int sizeBlocks = switch (tier) {
            case 1 -> {
                int s = 1_000 + rng.nextInt(15) * 1_000; // 1,000 .. 15,000 (< 16k)
                yield s;
            }
            case 2 -> 64_000;
            case 3 -> 128_000;
            default -> 256_000;
        };
        int halfSize = sizeBlocks / 2;

        PlanetArchetype archetype = PlanetArchetype.rollForTier(rng, tier);

        float gravity = switch (tier) {
            case 1 -> 0.30f + rng.nextFloat() * 0.25f;
            case 2 -> 0.90f + rng.nextFloat() * 0.20f;
            case 3 -> 1.50f + rng.nextFloat() * 0.50f;
            default -> 2.50f + rng.nextFloat() * 1.00f;
        };
        gravity = Math.round(gravity * 100f) / 100f;

        int tempOffset = rng.nextInt(31) - 15;
        int temperatureC = archetype.baseTemperatureC() + tempOffset;

        int baseHeight = 52 + rng.nextInt(34);
        int amplitude = 14 + rng.nextInt(28);
        double frequency = 0.008 + rng.nextDouble() * 0.016;
        int seaLevel = baseHeight - 6 + rng.nextInt(10);
        float oreMultiplier = switch (tier) {
            case 1 -> 1.2f + rng.nextFloat() * 0.8f;
            case 2 -> 2.0f + rng.nextFloat() * 1.0f;
            case 3 -> 2.8f + rng.nextFloat() * 1.2f;
            default -> 4.0f + rng.nextFloat() * 2.0f;
        };
        oreMultiplier = Math.round(oreMultiplier * 10f) / 10f;

        Block surfaceBlock = archetype.surfaceBlock();
        Block subsurfaceBlock = archetype.subsurfaceBlock();
        Block deepBlock = archetype.deepBlock();
        List<Block> primaryOres = PlanetResourceTables.rollResourceTable(rng, archetype, tier);

        String name = PREFIXES[rng.nextInt(PREFIXES.length)] + "-" + (10 + rng.nextInt(990)) + " " + SUFFIXES[rng.nextInt(SUFFIXES.length)];

        return new PlanetConfig(
                planetId,
                planetSeed,
                name,
                gx,
                gz,
                distanceLy,
                tier,
                sizeBlocks,
                halfSize,
                archetype,
                gravity,
                temperatureC,
                baseHeight,
                amplitude,
                frequency,
                seaLevel,
                oreMultiplier,
                surfaceBlock,
                subsurfaceBlock,
                deepBlock,
                primaryOres
        );
    }

    /**
     * Where a scan, warp or flight starts: the sector of the planet that dimension belongs to,
     * or (0, 0) for the Overworld and every other dimension.
     */
    public record Origin(int gx, int gz) {
        public static Origin of(ResourceLocation dimension) {
            String path = dimension.getPath();
            if (!dimension.getNamespace().equals("planetcraft") || !path.startsWith("planet_")) {
                return new Origin(0, 0);
            }
            long id = Long.parseUnsignedLong(path.substring("planet_".length()));
            return new Origin(sectorXFromId(id), sectorZFromId(id));
        }

        /** Light-years to a sector, never below 100. */
        public int distanceLy(int toGx, int toGz) {
            return Math.max(100, (int) Math.round(Math.hypot(toGx - gx, toGz - gz) * 120.0));
        }
    }

    public int distanceFrom(Origin origin) {
        return origin.distanceLy(gx, gz);
    }

    public int warpEnergyCost(Origin origin) {
        return warpEnergyCost(distanceFrom(origin));
    }

    /** FE required for a single warp based on distance in light-years. */
    public static int warpEnergyCost(int distanceLy) {
        return Math.max(10_000, distanceLy * 250);
    }

    /** FE required to warp back to the Overworld. */
    public static int homeWarpCost(Origin origin) {
        return warpEnergyCost(origin.distanceLy(0, 0));
    }

    public boolean isExtremeTemp() {
        return temperatureC > 50 || temperatureC < -15;
    }

    public boolean isHot() {
        return temperatureC > 50;
    }

    public boolean isCold() {
        return temperatureC < -15;
    }

    public boolean isIrradiated() {
        return archetype.irradiated();
    }

    public ResourceLocation dimensionLocation() {
        return ResourceLocation.fromNamespaceAndPath("planetcraft", "planet_" + Long.toUnsignedString(planetId));
    }
}
