package com.mark.planetcraft.harvest;

import appeng.api.stacks.AEItemKey;
import com.mark.planetcraft.planet.PlanetChunkGenerator;
import com.mark.planetcraft.planet.PlanetDimensionManager;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ThreadedLevelLightEngine;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Removes the next columns from a planet. Chunks that already exist are read and dug for real;
 * chunks nobody has generated are calculated from the seed, without loading them.
 */
public final class Harvesting {
    private static final int CHUNKS_AHEAD = 16;

    private Harvesting() {
    }

    /**
     * Mines up to {@code maxColumns} of the next chunk's columns; 256 takes everything left of it.
     * Returns what was in it, or null when the planet has nothing left to mine.
     */
    @Nullable
    public static Map<AEItemKey, Long> mineNext(MinecraftServer server, long planetId, int maxColumns) {
        ServerLevel level = PlanetDimensionManager.getOrCreatePlanet(server, planetId);
        if (!(level.getChunkSource().getGenerator() instanceof PlanetChunkGenerator generator)) return null;
        PlanetHarvestData data = PlanetHarvestData.get(server, planetId);

        int lastRing = generator.getConfig().halfSize() >> 4;
        long number = data.minedColumns();
        HarvestPattern.Column first = HarvestPattern.column(number);
        while (true) {
            if (HarvestPattern.squareSlot(first.chunkX(), first.chunkZ()) < data.squareSlots()) {
                number = (number / 256 + 1) * 256; // a square harvester took this chunk
            } else if (!generator.isInsidePlanet(first.x(), first.z())) {
                number++;
            } else {
                break;
            }
            if (Math.max(Math.abs(first.chunkX()), Math.abs(first.chunkZ())) > lastRing) return null;
            first = HarvestPattern.column(number);
        }
        // The pattern finishes one chunk (256 columns) before it starts the next
        long end = Math.min((number / 256 + 1) * 256, number + maxColumns);

        Map<AEItemKey, Long> yield = new LinkedHashMap<>();
        List<HarvestPattern.Column> columns = new ArrayList<>();
        for (long n = number; n < end; n++) {
            HarvestPattern.Column column = HarvestPattern.column(n);
            if (generator.isInsidePlanet(column.x(), column.z())) columns.add(column);
        }
        take(level, generator, data, first.chunkX(), first.chunkZ(), columns, null, yield);
        data.setMinedColumns(end);

        // Laser beams, visible to anyone on the planet nearby
        if (maxColumns >= 256) {
            int x = first.chunkX() << 4;
            int z = first.chunkZ() << 4;
            beam(level, x, z);
            beam(level, x + 15, z);
            beam(level, x, z + 15);
            beam(level, x + 15, z + 15);
            beam(level, x + 8, z + 8);
        } else {
            columns.forEach(column -> beam(level, column.x(), column.z()));
        }
        return yield;
    }

    /**
     * Moves on to the next square that still has something in it.
     * Returns how many chunk places of it are still to do, or 0 when the planet has no such square.
     */
    public static int findSquare(MinecraftServer server, long planetId) {
        ServerLevel level = PlanetDimensionManager.getOrCreatePlanet(server, planetId);
        if (!(level.getChunkSource().getGenerator() instanceof PlanetChunkGenerator generator)) return 0;
        PlanetHarvestData data = PlanetHarvestData.get(server, planetId);
        // The outermost square that can still reach into the planet
        int lastRing = ((generator.getConfig().halfSize() >> 4) + 9) >> 4;
        long slot = data.squareSlots();
        while (true) {
            HarvestPattern.Cell chunk = HarvestPattern.squareChunk(slot);
            if (!columnsLeft(generator, data, chunk).isEmpty()) break;
            slot++;
            int ring = Math.max(Math.abs((chunk.x() + 8) >> 4), Math.abs((chunk.z() + 8) >> 4));
            if (ring > lastRing) return 0;
        }
        // Skipped chunks hold nothing, so they can be marked as used up
        data.setSquareSlots(slot);

        HarvestPattern.Cell chunk = HarvestPattern.squareChunk(slot / 256 * 256);
        int x = chunk.x() << 4;
        int z = chunk.z() << 4;
        beam(level, x, z);
        beam(level, x + 255, z);
        beam(level, x, z + 255);
        beam(level, x + 255, z + 255);
        beam(level, x + 128, z + 128);
        return 256 - (int) (slot % 256);
    }

    /**
     * Harvests the next chunk place of the planet's squares into {@code yield}. Chunks that were
     * never generated are calculated on background threads, held in {@code computing} until their
     * turn; {@code chunksLeft} limits how far ahead. Returns false while the next one is not ready.
     */
    public static boolean mineSquareChunk(MinecraftServer server, long planetId, int chunksLeft,
                                          Map<Long, CompletableFuture<BlockState[]>> computing, Map<AEItemKey, Long> yield) {
        ServerLevel level = PlanetDimensionManager.getOrCreatePlanet(server, planetId);
        if (!(level.getChunkSource().getGenerator() instanceof PlanetChunkGenerator generator)) return true;
        PlanetHarvestData data = PlanetHarvestData.get(server, planetId);
        long slot = data.squareSlots();
        // Keep the background threads a few chunks ahead
        for (int i = 0; i < Math.min(CHUNKS_AHEAD, chunksLeft); i++) {
            HarvestPattern.Cell next = HarvestPattern.squareChunk(slot + i);
            long key = ChunkPos.asLong(next.x(), next.z());
            if (!computing.containsKey(key) && !data.isGenerated(key)) {
                computing.put(key, CompletableFuture.supplyAsync(
                        () -> generator.computeChunk(next.x(), next.z()), Util.backgroundExecutor()));
            }
        }
        HarvestPattern.Cell chunk = HarvestPattern.squareChunk(slot);
        long key = ChunkPos.asLong(chunk.x(), chunk.z());
        boolean generated = data.isGenerated(key);
        CompletableFuture<BlockState[]> computed = computing.get(key);
        if (!generated && !computed.isDone()) return false;
        computing.remove(key);
        List<HarvestPattern.Column> columns = columnsLeft(generator, data, chunk);
        if (!columns.isEmpty()) {
            take(level, generator, data, chunk.x(), chunk.z(), columns, generated ? null : computed.join(), yield);
        }
        data.setSquareSlots(slot + 1);
        return true;
    }

    /** The columns of a chunk that are inside the planet, may be mined and have not been. */
    private static List<HarvestPattern.Column> columnsLeft(PlanetChunkGenerator generator, PlanetHarvestData data,
                                                           HarvestPattern.Cell chunk) {
        List<HarvestPattern.Column> columns = new ArrayList<>();
        if (HarvestPattern.isLandingChunk(chunk.x(), chunk.z())) return columns;
        for (int i = 0; i < 256; i++) {
            int x = (chunk.x() << 4) + i % 16;
            int z = (chunk.z() << 4) + i / 16;
            if (generator.isInsidePlanet(x, z) && HarvestPattern.number(x, z) >= data.minedColumns()) {
                columns.add(new HarvestPattern.Column(x, z));
            }
        }
        return columns;
    }

    /** Collects some columns of one chunk, from the real blocks or else from the seed. */
    private static void take(ServerLevel level, PlanetChunkGenerator generator, PlanetHarvestData data, int chunkX,
                             int chunkZ, List<HarvestPattern.Column> columns, @Nullable BlockState[] computed,
                             Map<AEItemKey, Long> yield) {
        if (data.isGenerated(ChunkPos.asLong(chunkX, chunkZ))) {
            dig(level, level.getChunk(chunkX, chunkZ), columns, yield);
            return;
        }
        if (computed == null) computed = generator.computeChunk(chunkX, chunkZ);
        int minY = level.getMinBuildHeight();
        // Counted by block first: a chunk holds tens of thousands, and item keys are not free
        Map<Block, Integer> counts = new IdentityHashMap<>();
        for (HarvestPattern.Column column : columns) {
            for (int y = minY + 1; y < minY + level.getHeight(); y++) {
                BlockState state = computed[PlanetChunkGenerator.index(column.x() & 15, y - minY, column.z() & 15)];
                if (state != null) counts.merge(state.getBlock(), 1, Integer::sum);
            }
        }
        counts.forEach((block, count) -> collect(yield, block, count));
    }

    /**
     * Empties the columns of a real chunk straight in its sections and sends the chunk once.
     * Going through setBlock for every block would stall the server.
     */
    private static void dig(ServerLevel level, LevelChunk chunk, List<HarvestPattern.Column> columns, Map<AEItemKey, Long> yield) {
        BlockState air = Blocks.AIR.defaultBlockState();
        ThreadedLevelLightEngine light = level.getChunkSource().getLightEngine();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        List<BlockPos> removed = new ArrayList<>();
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir()) continue;
            int sectionY = chunk.getSectionYFromSectionIndex(i);
            for (HarvestPattern.Column column : columns) {
                for (int dy = 0; dy < 16; dy++) {
                    pos.set(column.x(), SectionPos.sectionToBlockCoord(sectionY, dy), column.z());
                    BlockState state = section.getBlockState(column.x() & 15, dy, column.z() & 15);
                    // Leave the floor, machines (block entities) and unbreakable blocks alone
                    if (pos.getY() <= level.getMinBuildHeight() || state.isAir() || state.hasBlockEntity()
                            || state.getDestroySpeed(level, pos) < 0) continue;
                    collect(yield, state.getBlock(), 1);
                    section.setBlockState(column.x() & 15, dy, column.z() & 15, air, false);
                    level.onBlockStateChange(pos, state, air);
                    removed.add(pos.immutable());
                }
            }
            if (section.hasOnlyAir()) light.updateSectionStatus(SectionPos.of(chunk.getPos(), sectionY), true);
        }
        if (removed.isEmpty()) return;

        Heightmap.primeHeightmaps(chunk, chunk.getPersistedStatus().heightmapsAfter());
        chunk.initializeLightSources();
        removed.forEach(light::checkBlock);
        chunk.setUnsaved(true);
        ClientboundLevelChunkWithLightPacket packet = new ClientboundLevelChunkWithLightPacket(chunk, light, null, null);
        level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false).forEach(player -> player.connection.send(packet));
    }

    private static void beam(ServerLevel level, int x, int z) {
        for (int y = 40; y < 200; y += 2) {
            level.sendParticles(ParticleTypes.END_ROD, x + 0.5, y, z + 0.5, 1, 0, 0, 0, 0);
        }
    }

    private static void collect(Map<AEItemKey, Long> yield, Block block, long amount) {
        if (block.asItem() != Items.AIR) {
            yield.merge(AEItemKey.of(block), amount, Long::sum);
        }
    }
}
