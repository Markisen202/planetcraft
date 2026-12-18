package com.mark.planetcraft.harvest;

import appeng.api.stacks.AEItemKey;
import com.mark.planetcraft.planet.PlanetChunkGenerator;
import com.mark.planetcraft.planet.PlanetDimensionManager;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * What a whole planet holds. Up to 256 million chunks cannot be calculated one by one, so a
 * random sample of them is, and the result is scaled up to the planet's size.
 */
public final class PlanetSurvey {
    private static final int SAMPLES = 4096;
    private static final int TASKS = 8;

    private PlanetSurvey() {
    }

    /** Starts the survey on background threads. What was already harvested is subtracted. */
    public static CompletableFuture<Map<AEItemKey, Long>> start(MinecraftServer server, long planetId) {
        PlanetChunkGenerator generator = PlanetDimensionManager.createGenerator(server, planetId);
        PlanetHarvestData data = PlanetHarvestData.get(server, planetId);
        int halfSize = generator.getConfig().halfSize();
        int first = -halfSize >> 4;
        long side = ((halfSize - 1) >> 4) - first + 1;
        long chunks = side * side;
        double left = 1 - Math.min(1.0, (data.minedColumns() + data.squareSlots() * 256.0) / (chunks * 256.0));

        // Small planets are calculated completely
        int samples = (int) Math.min(SAMPLES, chunks);
        Random random = new Random(generator.getConfig().planetSeed());
        List<HarvestPattern.Cell> cells = new ArrayList<>(samples);
        for (int i = 0; i < samples; i++) {
            long index = samples == chunks ? i : random.nextLong(chunks);
            cells.add(new HarvestPattern.Cell(first + (int) (index % side), first + (int) (index / side)));
        }

        List<CompletableFuture<Map<Block, Long>>> tasks = new ArrayList<>();
        for (int task = 0; task < TASKS; task++) {
            int start = task;
            tasks.add(CompletableFuture.supplyAsync(() -> count(generator, cells, start), Util.backgroundExecutor()));
        }
        double scale = left * chunks / samples;
        return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new)).thenApply(done -> {
            Map<Block, Long> total = new HashMap<>();
            tasks.forEach(task -> task.join().forEach((block, count) -> total.merge(block, count, Long::sum)));
            Map<AEItemKey, Long> yield = new LinkedHashMap<>();
            total.forEach((block, count) -> {
                long amount = Math.round(count * scale);
                if (block.asItem() != Items.AIR && amount > 0) yield.merge(AEItemKey.of(block), amount, Long::sum);
            });
            return yield;
        });
    }

    private static Map<Block, Long> count(PlanetChunkGenerator generator, List<HarvestPattern.Cell> cells, int start) {
        Map<Block, Long> counts = new IdentityHashMap<>();
        for (int i = start; i < cells.size(); i += TASKS) {
            BlockState[] blocks = generator.computeChunk(cells.get(i).x(), cells.get(i).z());
            // The bottom layer (the first 256 entries) is the floor and stays
            for (int index = 256; index < blocks.length; index++) {
                if (blocks[index] != null) counts.merge(blocks[index].getBlock(), 1L, Long::sum);
            }
        }
        return counts;
    }
}
