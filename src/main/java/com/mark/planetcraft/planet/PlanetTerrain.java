package com.mark.planetcraft.planet;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Landforms of the archetypes that differ from the usual rolling ground. Like the rest of the
 * generator, each is a pure function of the seed, evaluated column by column.
 */
public final class PlanetTerrain {
    /** Radius around (0, 0) that is always solid ground, so players can arrive safely. */
    private static final int LANDING_RADIUS = 48;

    private PlanetTerrain() {
    }

    public enum Style {
        /** Solid ground down to the bedrock. */
        ROLLING,
        /** Rolling ground with glowing crystal spires. */
        SPIRES,
        /** Floating asteroids over the void. */
        ISLANDS,
        /** Stepped plateaus over the void, cut by deep rifts. */
        PLATEAUS;

        /** Bottom of the world; must match the archetype's dimension type, as must {@link #depth}. */
        public int minY() {
            return this == PLATEAUS ? -256 : -64;
        }

        public int depth() {
            return this == PLATEAUS ? 576 : 384;
        }

        public boolean overVoid() {
            return this == ISLANDS || this == PLATEAUS;
        }
    }

    /** One solid stretch of a column; both ends inclusive. */
    public record PlanetSlab(int bottom, int top) {
    }

    private static long cellHash(long seed, long salt, int cellX, int cellZ) {
        return PlanetNoise.mix64(seed ^ salt ^ PlanetNoise.mix64(PlanetConfig.idFromSector(cellX, cellZ)));
    }

    /** A number from 0 to 1 taken from 8 bits of a hash. */
    private static double part(long hash, int shift) {
        return (hash >>> shift & 0xFF) / 255.0;
    }

    static final class Islands {
        private static final int CELL = 48;
        private final PlanetConfig config;
        private final PlanetNoise noise;

        Islands(PlanetConfig config, PlanetNoise noise) {
            this.config = config;
            this.noise = noise;
        }

        List<PlanetSlab> slabs(int x, int z) {
            List<PlanetSlab> slabs = new ArrayList<>(2);
            // Ragged edges and lumpy faces, shared by all asteroids
            double edge = noise.fbm2D(x * 0.07, z * 0.07, 3) * 0.3;
            double lumps = noise.fbm2D(x * 0.09 + 40.0, z * 0.09 - 40.0, 3);

            // The central asteroid players arrive on
            add(slabs, Math.hypot(x, z) / (LANDING_RADIUS + 8.0) + edge * 0.5, config.baseHeight(), 10.0, 34.0, lumps);

            int cellX = Math.floorDiv(x, CELL);
            int cellZ = Math.floorDiv(z, CELL);
            for (int gx = cellX - 1; gx <= cellX + 1; gx++) {
                for (int gz = cellZ - 1; gz <= cellZ + 1; gz++) {
                    long h = cellHash(config.planetSeed(), 0x2545F4914F6CDD1DL, gx, gz);
                    if (part(h, 0) > 0.75) {
                        continue;
                    }
                    double cx = (gx + part(h, 8)) * CELL;
                    double cz = (gz + part(h, 16)) * CELL;
                    double radius = 10.0 + part(h, 24) * part(h, 24) * 28.0;
                    if (Math.hypot(cx, cz) < LANDING_RADIUS + radius + 12.0) {
                        continue;
                    }
                    double cy = config.baseHeight() - 30.0 + part(h, 32) * 70.0;
                    add(slabs, Math.hypot(x - cx, z - cz) / radius + edge, cy, radius * 0.3, radius * 0.8, lumps);
                }
            }
            return slabs;
        }

        /** Adds the column of an asteroid; {@code distance} is 0 at its middle and 1 at its edge. */
        private static void add(List<PlanetSlab> slabs, double distance, double centerY, double above, double below, double lumps) {
            if (distance >= 1.0) {
                return;
            }
            double shape = Math.sqrt(1.0 - Math.max(0.0, distance) * Math.max(0.0, distance));
            int top = (int) Math.round(centerY + above * shape + lumps * 4.0);
            int bottom = (int) Math.round(centerY - below * shape + lumps * 7.0);
            if (bottom <= top) {
                slabs.add(new PlanetSlab(bottom, top));
            }
        }

        int surfaceHeight(int x, int z) {
            return highest(slabs(x, z));
        }
    }

    static final class Plateaus {
        private static final int STEP = 9;
        private final PlanetConfig config;
        private final PlanetNoise noise;

        Plateaus(PlanetConfig config, PlanetNoise noise) {
            this.config = config;
            this.noise = noise;
        }

        List<PlanetSlab> slabs(int x, int z) {
            // Jittered so the landing ground does not end in a perfect circle
            double fromCenter = Math.hypot(x, z) + noise.fbm2D(x * 0.05, z * 0.05, 2) * 16.0;
            // Rifts follow the lines where a slow noise crosses zero; a little jitter frays the walls
            double rift = Math.abs(noise.fbm2D(x * 0.009 + 300.0, z * 0.009 - 300.0, 2))
                    + noise.noise2D(x * 0.15, z * 0.15) * 0.012;
            if (rift < 0.045 && fromCenter > LANDING_RADIUS) {
                return List.of();
            }
            double level = noise.fbm2D(x * 0.006, z * 0.006, 3);
            int steps = fromCenter > LANDING_RADIUS ? (int) Math.round(level * 6.0) : 0;
            int top = config.baseHeight() + steps * STEP + (int) Math.round(noise.fbm2D(x * 0.05, z * 0.05, 2) * 2.0);
            // A deep, ragged underside, a little thinner towards the rifts so their walls stay tall
            double thickness = 185.0 + noise.fbm2D(x * 0.02 - 70.0, z * 0.02 + 70.0, 3) * 55.0;
            if (fromCenter > LANDING_RADIUS) {
                thickness *= Math.min(1.0, 0.8 + (rift - 0.045) * 2.5);
            }
            return List.of(new PlanetSlab(top - Math.max(6, (int) Math.round(thickness)), top));
        }

        int surfaceHeight(int x, int z) {
            return highest(slabs(x, z));
        }
    }

    private static int highest(List<PlanetSlab> slabs) {
        int top = Integer.MIN_VALUE;
        for (PlanetSlab slab : slabs) {
            top = Math.max(top, slab.top());
        }
        return top;
    }

    static final class Spires {
        private static final int CELL = 40;
        private final PlanetConfig config;

        Spires(PlanetConfig config) {
            this.config = config;
        }

        /** Adds spire blocks above the ground at {@code groundY}. */
        void fill(BlockState[] column, int minY, int x, int z, int groundY) {
            int cellX = Math.floorDiv(x, CELL);
            int cellZ = Math.floorDiv(z, CELL);
            for (int gx = cellX - 1; gx <= cellX + 1; gx++) {
                for (int gz = cellZ - 1; gz <= cellZ + 1; gz++) {
                    long h = cellHash(config.planetSeed(), 0x6C62272E07BB0142L, gx, gz);
                    if (part(h, 0) > 0.45) {
                        continue;
                    }
                    double cx = Math.floor((gx + part(h, 8)) * CELL);
                    double cz = Math.floor((gz + part(h, 16)) * CELL);
                    double radius = 2.5 + part(h, 24) * 4.5;
                    if (Math.hypot(cx, cz) < 24.0) {
                        continue;
                    }
                    double distance = Math.hypot(x - cx, z - cz);
                    if (distance > radius) {
                        continue;
                    }
                    double height = radius * (5.0 + part(h, 32) * 4.0);
                    // A needle: tallest in the middle, falling off faster than a cone
                    double share = 1.0 - distance / radius;
                    int rise = (int) Math.round(height * Math.pow(share, 1.3));
                    if (rise <= 0) {
                        continue;
                    }
                    // Measured from the sea or base level, so the spire keeps its shape on slopes
                    int top = Math.min(250, Math.max(config.baseHeight(), config.seaLevel()) + rise);
                    for (int y = groundY + 1; y <= top; y++) {
                        long speckle = PlanetNoise.mix64(config.planetSeed() ^ (x * 341873128712L) ^ (z * 132897987541L) ^ y);
                        boolean glows = distance == 0.0 || Long.remainderUnsigned(speckle, 9) == 0;
                        column[y - minY] = (glows ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.AMETHYST_BLOCK).defaultBlockState();
                    }
                    if (top > groundY && distance == 0.0) {
                        column[top + 1 - minY] = Blocks.AMETHYST_CLUSTER.defaultBlockState();
                    }
                }
            }
        }
    }
}
