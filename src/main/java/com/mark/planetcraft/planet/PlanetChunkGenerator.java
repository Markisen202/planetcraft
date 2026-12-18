package com.mark.planetcraft.planet;

import com.mark.planetcraft.harvest.HarvestPattern;
import com.mark.planetcraft.harvest.PlanetHarvestData;
import com.mark.planetcraft.planet.PlanetTerrain.PlanetSlab;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * Generates finite, seed-defined alien planets with void edges beyond halfSize,
 * craters, caves, archetype-specific landforms (see {@link PlanetTerrain}) and ore veins.
 */
public class PlanetChunkGenerator extends ChunkGenerator {

    public static final MapCodec<PlanetChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            Codec.LONG.fieldOf("world_seed").forGetter(g -> g.worldSeed),
            Codec.LONG.fieldOf("planet_id").forGetter(g -> g.planetId)
    ).apply(instance, PlanetChunkGenerator::new));

    private final long worldSeed;
    private final long planetId;
    private final PlanetConfig config;
    private final PlanetNoise noise;
    private final PlanetTerrain.Islands islands;
    private final PlanetTerrain.Plateaus plateaus;
    private final PlanetTerrain.Spires spires;
    private volatile PlanetHarvestData harvestData;

    public PlanetChunkGenerator(BiomeSource biomeSource, long worldSeed, long planetId) {
        super(biomeSource);
        this.worldSeed = worldSeed;
        this.planetId = planetId;
        this.config = PlanetConfig.fromWorldSeed(worldSeed, planetId);
        this.noise = new PlanetNoise(config.planetSeed());
        this.islands = new PlanetTerrain.Islands(config, noise);
        this.plateaus = new PlanetTerrain.Plateaus(config, noise);
        this.spires = new PlanetTerrain.Spires(config);
    }

    /** Set by the dimension manager before the level starts generating chunks. */
    public void setHarvestData(PlanetHarvestData data) {
        this.harvestData = data;
    }

    public PlanetConfig getConfig() {
        return config;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    /** Height of the highest ground block, or the bottom of the world where there is none. */
    public int sampleSurfaceHeight(int x, int z) {
        return switch (config.archetype().terrain()) {
            case ISLANDS -> Math.max(getMinY(), islands.surfaceHeight(x, z));
            case PLATEAUS -> Math.max(getMinY(), plateaus.surfaceHeight(x, z));
            default -> rollingHeight(x, z);
        };
    }

    private int rollingHeight(int x, int z) {
        double n = noise.fbm2D(x * config.frequency(), z * config.frequency(), 4);
        double ridge = Math.abs(noise.fbm2D(x * config.frequency() * 0.5 + 100.0, z * config.frequency() * 0.5 - 100.0, 2));
        double craters = noise.craterOffset(x, z) * config.archetype().craterStrength();
        int h = (int) Math.round(config.baseHeight() + n * config.amplitude() + ridge * 10.0 + craters);
        return Math.max(-50, Math.min(250, h));
    }

    public boolean isInsidePlanet(int x, int z) {
        int half = config.halfSize();
        return x >= -half && x <= half && z >= -half && z <= half;
    }

    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomeManager, StructureManager structureManager, ChunkAccess chunk, GenerationStep.Carving step) {
        // Caves are carved during fillFromNoise for speed and determinism.
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structureManager, RandomState random, ChunkAccess chunk) {
        // Surface layers are placed directly in fillFromNoise.
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {
        ChunkPos chunkPos = level.getCenter();
        if (!isInsidePlanet(chunkPos.getMinBlockX(), chunkPos.getMinBlockZ())) {
            return;
        }
        Holder<Biome> biome = level.getBiome(chunkPos.getWorldPosition().atY(level.getMaxBuildHeight() - 1));
        WorldgenRandom worldgenRandom = new WorldgenRandom(new LegacyRandomSource(level.getSeed()));
        worldgenRandom.setDecorationSeed(level.getSeed(), chunkPos.getMinBlockX(), chunkPos.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(level, biome, chunkPos, worldgenRandom);
    }

    @Override
    public int getGenDepth() {
        return config.archetype().terrain().depth();
    }

    /** Index into the array returned by {@link #computeChunk}; y counts up from the bottom. */
    public static int index(int lx, int y, int lz) {
        return (y << 8) | (lz << 4) | lx;
    }

    /**
     * Every block of a freshly generated chunk (null = air), as a pure function of the seed.
     * Used both for world generation and to harvest chunks that were never generated.
     */
    public BlockState[] computeChunk(int chunkX, int chunkZ) {
        BlockState[] blocks = new BlockState[getGenDepth() * 256];
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        int minY = getMinY();
        // Lowest and highest ground block per column; empty columns have bottom > top
        int[] bottoms = new int[256];
        int[] tops = new int[256];
        BlockState[] column = new BlockState[getGenDepth()];

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int i = lz * 16 + lx;
                bottoms[i] = Integer.MAX_VALUE;
                tops[i] = Integer.MIN_VALUE;
                if (!isInsidePlanet(startX + lx, startZ + lz)) {
                    continue;
                }
                Arrays.fill(column, null);
                long range = fillColumn(column, startX + lx, startZ + lz);
                if (range != NO_GROUND) {
                    bottoms[i] = (int) (range >> 32);
                    tops[i] = (int) range;
                }
                for (int dy = 0; dy < column.length; dy++) {
                    blocks[index(lx, dy, lz)] = column[dy];
                }
            }
        }

        placeVeins(blocks, bottoms, tops, chunkX, chunkZ);
        return blocks;
    }

    /** Roughly the rock in a chunk of solid ground. */
    private static final float SOLID_CHUNK_BLOCKS = 256 * 120;
    private static final long NO_GROUND = Long.MIN_VALUE;

    private static long range(int bottom, int top) {
        return ((long) bottom << 32) | (top & 0xFFFFFFFFL);
    }

    /**
     * Writes one column inside the planet, without ores, into {@code column} (index 0 = bottom of
     * the world). Returns the range of its ground blocks, or {@link #NO_GROUND}.
     */
    private long fillColumn(BlockState[] column, int x, int z) {
        return switch (config.archetype().terrain()) {
            case ISLANDS -> fillSlabs(column, x, z, islands.slabs(x, z));
            case PLATEAUS -> fillSlabs(column, x, z, plateaus.slabs(x, z));
            case SPIRES -> {
                // Spires are not counted as ground, so ore veins stay below them
                long ground = fillRolling(column, x, z);
                spires.fill(column, getMinY(), x, z, (int) ground);
                yield ground;
            }
            default -> fillRolling(column, x, z);
        };
    }

    /** Solid ground from the bedrock up to the surface, with fluid up to sea level. */
    private long fillRolling(BlockState[] column, int x, int z) {
        int minY = getMinY();
        PlanetArchetype arch = config.archetype();
        int topY = rollingHeight(x, z);
        column[0] = Blocks.BEDROCK.defaultBlockState();
        fillGround(column, x, z, minY + 1, topY, arch.hasFluid() && topY < config.seaLevel());
        if (arch.hasFluid()) {
            for (int y = topY + 1; y <= config.seaLevel(); y++) {
                column[y - minY] = arch.fluidBlock().defaultBlockState();
            }
        }
        return range(minY, topY);
    }

    /** Ground hanging over the void: no bedrock and no fluid. */
    private long fillSlabs(BlockState[] column, int x, int z, List<PlanetSlab> slabs) {
        if (slabs.isEmpty()) {
            return NO_GROUND;
        }
        int bottom = Integer.MAX_VALUE;
        int top = Integer.MIN_VALUE;
        for (PlanetSlab slab : slabs) {
            fillGround(column, x, z, slab.bottom(), slab.top(), false);
            bottom = Math.min(bottom, slab.bottom());
            top = Math.max(top, slab.top());
        }
        return range(bottom, top);
    }

    private void fillGround(BlockState[] column, int x, int z, int bottomY, int topY, boolean submerged) {
        int minY = getMinY();
        BlockState deep = config.deepBlock().defaultBlockState();
        BlockState subsurface = config.subsurfaceBlock().defaultBlockState();
        BlockState surface = config.surfaceBlock().defaultBlockState();
        for (int y = bottomY; y <= topY; y++) {
            // Simple 3D cave carving between bottomY+2 and topY-5
            if (y > bottomY + 2 && y < topY - 4) {
                double cave = noise.noise3D(x * 0.045, y * 0.06, z * 0.045);
                if (cave > 0.56) {
                    continue;
                }
            }
            if (y == topY) {
                column[y - minY] = submerged ? subsurface : surface;
            } else if (y >= topY - 4) {
                column[y - minY] = subsurface;
            } else {
                column[y - minY] = deep;
            }
        }
    }

    /** Veins stay inside their own chunk, so the result does not depend on generation order. */
    private void placeVeins(BlockState[] blocks, int[] bottoms, int[] tops, int chunkX, int chunkZ) {
        long chunkSeed = PlanetNoise.mix64(config.planetSeed() ^ (chunkX * 341873128712L) ^ (chunkZ * 132897987541L));
        Random rng = new Random(chunkSeed);

        List<Block> common = new ArrayList<>();
        List<Block> allthemodium = new ArrayList<>();
        for (Block ore : config.primaryOres()) {
            (PlanetResourceTables.isAllthemodium(ore) ? allthemodium : common).add(ore);
        }

        boolean overVoid = config.archetype().terrain().overVoid();
        float richness = 1.0f;
        if (overVoid) {
            // Far less rock than solid ground: fewer veins, though still about twice as dense
            long solid = Arrays.stream(blocks).filter(Objects::nonNull).count();
            richness = Math.min(1.0f, 2.0f * solid / SOLID_CHUNK_BLOCKS);
        }
        int veins = Math.round(65 * config.oreMultiplier() * richness);
        for (int i = 0; i < veins; i++) {
            Block ore = common.get(rng.nextInt(common.size()));
            // Ancient Debris forms small veins
            int size = PlanetResourceTables.isRareOre(ore) ? 2 + rng.nextInt(3) : 10 + rng.nextInt(13);
            placeVein(blocks, bottoms, tops, rng, ore, size);
        }

        // Allthemodium-family ores: one small vein in every 4th chunk on T3, two per chunk on T4
        int rareVeins = allthemodium.isEmpty() ? 0
                : config.tier() >= 4 ? 2 : rng.nextInt(4) == 0 ? 1 : 0;
        for (int i = 0; i < rareVeins; i++) {
            placeVein(blocks, bottoms, tops, rng, allthemodium.get(rng.nextInt(allthemodium.size())), 2 + rng.nextInt(3));
        }
    }

    private void placeVein(BlockState[] blocks, int[] bottoms, int[] tops, Random rng, Block ore, int size) {
        int minY = getMinY();
        int lx = rng.nextInt(16);
        int lz = rng.nextInt(16);
        // Over the void, look for another column so the vein is not lost
        for (int tries = 0; tries < 32 && bottoms[lz * 16 + lx] > tops[lz * 16 + lx]; tries++) {
            lx = rng.nextInt(16);
            lz = rng.nextInt(16);
        }
        if (bottoms[lz * 16 + lx] > tops[lz * 16 + lx]) {
            return;
        }
        int bottom = bottoms[lz * 16 + lx];
        int top = tops[lz * 16 + lx];
        int y;
        if (config.archetype().terrain().overVoid()) {
            y = bottom + rng.nextInt(top - bottom + 1);
        } else {
            int lowest = bottom + 6;
            y = lowest + rng.nextInt(Math.max(1, Math.max(lowest + 10, top - 2) - lowest));
        }
        BlockState oreState = ore.defaultBlockState();
        for (int v = 0; v < size; v++) {
            if (y > minY && y < minY + getGenDepth()) {
                int i = index(lx, y - minY, lz);
                BlockState existing = blocks[i];
                if (existing != null && existing.getBlock() != Blocks.BEDROCK && existing.getFluidState().isEmpty()) {
                    blocks[i] = oreState;
                }
            }
            lx = Math.max(0, Math.min(15, lx + rng.nextInt(3) - 1));
            lz = Math.max(0, Math.min(15, lz + rng.nextInt(3) - 1));
            y += rng.nextInt(3) - 1;
        }
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
        ChunkPos chunkPos = chunk.getPos();
        int minY = chunk.getMinBuildHeight();
        PlanetHarvestData harvest = harvestData;
        long mined = 0;
        boolean squareMined = false;
        if (harvest != null) {
            harvest.markGenerated(chunkPos.toLong());
            mined = harvest.minedColumns();
            squareMined = HarvestPattern.squareSlot(chunkPos.x, chunkPos.z) < harvest.squareSlots();
        }

        BlockState[] blocks = computeChunk(chunkPos.x, chunkPos.z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                long column = HarvestPattern.number(chunkPos.getMinBlockX() + lx, chunkPos.getMinBlockZ() + lz);
                // Harvested columns stay empty down to the bedrock
                int height = column >= 0 && (squareMined || column < mined) ? 1 : getGenDepth();
                for (int dy = 0; dy < height; dy++) {
                    BlockState state = blocks[index(lx, dy, lz)];
                    if (state == null) {
                        continue;
                    }
                    pos.set(lx, minY + dy, lz);
                    chunk.setBlockState(pos, state, false);
                    oceanFloor.update(lx, minY + dy, lz, state);
                    worldSurface.update(lx, minY + dy, lz, state);
                }
            }
        }

        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        // Ores are part of computeChunk; planets get no other world features.
    }

    @Override
    public int getSeaLevel() {
        return config.seaLevel();
    }

    @Override
    public int getMinY() {
        return config.archetype().terrain().minY();
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        if (!isInsidePlanet(x, z)) {
            return level.getMinBuildHeight();
        }
        int h = sampleSurfaceHeight(x, z);
        if (h == getMinY() && config.archetype().terrain().overVoid()) {
            return level.getMinBuildHeight();
        }
        if (config.archetype().hasFluid() && type.isOpaque().negate().test(Blocks.WATER.defaultBlockState())) {
            return Math.max(h, config.seaLevel());
        }
        return h + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor height, RandomState random) {
        BlockState[] states = new BlockState[getGenDepth()];
        if (isInsidePlanet(x, z)) {
            fillColumn(states, x, z);
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int i = 0; i < states.length; i++) {
            if (states[i] == null) {
                states[i] = air;
            }
        }
        return new NoiseColumn(getMinY(), states);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("Planet: " + config.name() + " (#" + config.planetId() + ")");
        info.add("Archetype: " + config.archetype().displayName() + " | Size: " + config.sizeBlocks() + "x" + config.sizeBlocks() + " | Gravity: " + config.gravity() + "g");
    }
}
