package com.mark.planetcraft.planet;

/**
 * Fast, deterministic 2D/3D value noise and crater synthesis seeded per planet.
 */
public final class PlanetNoise {
    private final long seed;

    public PlanetNoise(long seed) {
        this.seed = seed;
    }

    public static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xbf58476d1ce4e5b9L;
        z = (z ^ (z >>> 27)) * 0x94d049bb133111ebL;
        return z ^ (z >>> 31);
    }

    private double hash2D(int x, int z) {
        long h = mix64(seed ^ (x * 0x9e3779b97f4a7c15L) ^ (z * 0xc2b2ae3d27d4eb4fL));
        return ((h >>> 11) * 0x1.0p-53) * 2.0 - 1.0;
    }

    private double hash3D(int x, int y, int z) {
        long h = mix64(seed ^ (x * 0x9e3779b97f4a7c15L) ^ (y * 0xbf58476d1ce4e5b9L) ^ (z * 0xc2b2ae3d27d4eb4fL));
        return ((h >>> 11) * 0x1.0p-53) * 2.0 - 1.0;
    }

    private static double smoothstep(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + t * (b - a);
    }

    public double noise2D(double x, double z) {
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        double xf = smoothstep(x - xi);
        double zf = smoothstep(z - zi);

        double n00 = hash2D(xi, zi);
        double n10 = hash2D(xi + 1, zi);
        double n01 = hash2D(xi, zi + 1);
        double n11 = hash2D(xi + 1, zi + 1);

        return lerp(lerp(n00, n10, xf), lerp(n01, n11, xf), zf);
    }

    public double fbm2D(double x, double z, int octaves) {
        double sum = 0.0;
        double amp = 0.5;
        double freq = 1.0;
        double norm = 0.0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise2D(x * freq, z * freq);
            norm += amp;
            amp *= 0.5;
            freq *= 2.05;
        }
        return sum / norm;
    }

    public double noise3D(double x, double y, double z) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        int zi = (int) Math.floor(z);
        double xf = smoothstep(x - xi);
        double yf = smoothstep(y - yi);
        double zf = smoothstep(z - zi);

        double c000 = hash3D(xi, yi, zi);
        double c100 = hash3D(xi + 1, yi, zi);
        double c010 = hash3D(xi, yi + 1, zi);
        double c110 = hash3D(xi + 1, yi + 1, zi);
        double c001 = hash3D(xi, yi, zi + 1);
        double c101 = hash3D(xi + 1, yi, zi + 1);
        double c011 = hash3D(xi, yi + 1, zi + 1);
        double c111 = hash3D(xi + 1, yi + 1, zi + 1);

        double x00 = lerp(c000, c100, xf);
        double x10 = lerp(c010, c110, xf);
        double x01 = lerp(c001, c101, xf);
        double x11 = lerp(c011, c111, xf);

        return lerp(lerp(x00, x10, yf), lerp(x01, x11, yf), zf);
    }

    /**
     * Cellular crater depression + raised rim, deterministic from grid cell.
     */
    public double craterOffset(int x, int z) {
        double cellSize = 64.0;
        int cx = (int) Math.floor(x / cellSize);
        int cz = (int) Math.floor(z / cellSize);

        double best = 0.0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int gx = cx + dx;
                int gz = cz + dz;
                long cellHash = mix64(seed ^ (gx * 0x517cc1b727220a95L) ^ (gz * 0x94d049bb133111ebL));
                if ((cellHash & 7L) != 0L) {
                    continue; // ~12.5% of cells contain a crater
                }
                double ox = (gx + ((cellHash >>> 8 & 0xFF) / 255.0)) * cellSize;
                double oz = (gz + ((cellHash >>> 16 & 0xFF) / 255.0)) * cellSize;
                double radius = 12.0 + ((cellHash >>> 24 & 0xFF) / 255.0) * 22.0;

                double dist = Math.hypot(x - ox, z - oz) / radius;
                if (dist < 1.25) {
                    if (dist < 0.85) {
                        double bowl = (dist / 0.85);
                        best -= (1.0 - bowl * bowl) * 10.0;
                    } else {
                        double rim = 1.0 - Math.abs(dist - 1.0) / 0.25;
                        best += Math.max(0.0, rim) * 3.5;
                    }
                }
            }
        }
        return best;
    }
}
