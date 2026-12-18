package com.mark.planetcraft.harvest;

/**
 * Fixed order in which harvesters consume a planet's columns: a square spiral of chunks
 * starting outside the landing area, row by row inside each chunk. Because the order is
 * fixed, "what has been mined" is a single number per planet.
 */
public final class HarvestPattern {
    /** Chunk rings around (0, 0) that are never mined, so the landing area survives. */
    public static final int FIRST_RING = 4;
    private static final long FIRST_CHUNK = (2L * FIRST_RING - 1) * (2L * FIRST_RING - 1);

    private HarvestPattern() {
    }

    public record Column(int x, int z) {
        public int chunkX() { return x >> 4; }
        public int chunkZ() { return z >> 4; }
    }

    public record Cell(int x, int z) {
    }

    public static Column column(long number) {
        long chunk = FIRST_CHUNK + number / 256;
        int within = (int) (number % 256);
        Cell cell = spiralCell(chunk);
        return new Column((cell.x() << 4) + within % 16, (cell.z() << 4) + within / 16);
    }

    /** Inverse of {@link #column}; -1 for columns that are never mined. */
    public static long number(int x, int z) {
        int cx = x >> 4;
        int cz = z >> 4;
        if (isLandingChunk(cx, cz)) return -1;
        return (spiralIndex(cx, cz) - FIRST_CHUNK) * 256 + (z & 15) * 16 + (x & 15);
    }

    public static boolean isLandingChunk(int chunkX, int chunkZ) {
        return Math.max(Math.abs(chunkX), Math.abs(chunkZ)) < FIRST_RING;
    }

    // Squares of 16x16 chunks, for harvesters that take a whole one per flight. They spiral out
    // the same way; square 0 is centred on (0, 0). A "slot" is one chunk's place in that order.

    /** The chunk at a slot, in chunk coordinates. */
    public static Cell squareChunk(long slot) {
        Cell square = spiralCell(slot / 256);
        int within = (int) (slot % 256);
        return new Cell((square.x() << 4) - 8 + within % 16, (square.z() << 4) - 8 + within / 16);
    }

    /** Inverse of {@link #squareChunk}. */
    public static long squareSlot(int chunkX, int chunkZ) {
        return spiralIndex((chunkX + 8) >> 4, (chunkZ + 8) >> 4) * 256
                + ((chunkZ + 8) & 15) * 16 + ((chunkX + 8) & 15);
    }

    /** Position of a cell in a square spiral around cell (0, 0). */
    private static long spiralIndex(int x, int z) {
        int ring = Math.max(Math.abs(x), Math.abs(z));
        if (ring == 0) return 0;
        long side = 2L * ring;
        long offset;
        if (z == -ring && x < ring) offset = x + ring;
        else if (x == ring && z < ring) offset = side + z + ring;
        else if (z == ring && x > -ring) offset = 2 * side + ring - x;
        else offset = 3 * side + ring - z;
        return (side - 1) * (side - 1) + offset;
    }

    private static Cell spiralCell(long index) {
        if (index == 0) return new Cell(0, 0);
        int ring = (int) ((Math.sqrt((double) index) + 1) / 2);
        long side = 2L * ring;
        long offset = index - (side - 1) * (side - 1);
        int step = (int) (offset % side);
        return switch ((int) (offset / side)) {
            case 0 -> new Cell(-ring + step, -ring);
            case 1 -> new Cell(ring, -ring + step);
            case 2 -> new Cell(ring - step, ring);
            default -> new Cell(-ring, ring - step);
        };
    }
}
