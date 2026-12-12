package com.mark.planetcraft.planet;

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

import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * Generates finite, seed-defined alien planets with void edges beyond halfSize,
 * craters, caves, and rich archetype-specific ore veins.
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

    public PlanetChunkGenerator(BiomeSource biomeSource, long worldSeed, long planetId) {
        super(biomeSource);
        this.worldSeed = worldSeed;
        this.planetId = planetId;
        this.config = PlanetConfig.fromWorldSeed(worldSeed, planetId);
        this.noise = new PlanetNoise(config.planetSeed());
    }

    public PlanetConfig getConfig() {
        return config;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    public int sampleSurfaceHeight(int x, int z) {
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
        return 384;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
        ChunkPos chunkPos = chunk.getPos();
        int startX = chunkPos.getMinBlockX();
        int startZ = chunkPos.getMinBlockZ();
        int minY = chunk.getMinBuildHeight();

        PlanetArchetype arch = config.archetype();
        BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
        BlockState deep = config.deepBlock().defaultBlockState();
        BlockState subsurface = config.subsurfaceBlock().defaultBlockState();
        BlockState surface = config.surfaceBlock().defaultBlockState();
        BlockState fluid = arch.fluidBlock().defaultBlockState();
        boolean hasFluid = arch.hasFluid();
        int seaLevel = config.seaLevel();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);

        for (int lx = 0; lx < 16; lx++) {
            int wx = startX + lx;
            for (int lz = 0; lz < 16; lz++) {
                int wz = startZ + lz;
                if (!isInsidePlanet(wx, wz)) {
                    continue;
                }

                int topY = sampleSurfaceHeight(wx, wz);
                for (int y = minY; y <= Math.max(topY, hasFluid ? seaLevel : topY); y++) {
                    BlockState state;
                    if (y == minY) {
                        state = bedrock;
                    } else if (y <= topY) {
                        // Simple 3D cave carving between minY+3 and topY-5
                        if (y > minY + 3 && y < topY - 4) {
                            double cave = noise.noise3D(wx * 0.045, y * 0.06, wz * 0.045);
                            if (cave > 0.56) {
                                continue;
                            }
                        }
                        if (y == topY) {
                            state = (hasFluid && topY < seaLevel) ? subsurface : surface;
                        } else if (y >= topY - 4) {
                            state = subsurface;
                        } else {
                            state = deep;
                        }
                    } else {
                        state = fluid;
                    }

                    pos.set(lx, y, lz);
                    chunk.setBlockState(pos, state, false);
                    oceanFloor.update(lx, y, lz, state);
                    worldSurface.update(lx, y, lz, state);
                }
            }
        }

        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        ChunkPos cp = chunk.getPos();
        int startX = cp.getMinBlockX();
        int startZ = cp.getMinBlockZ();

        // Quick bounds check: skip chunks completely outside the planet
        if (!isInsidePlanet(startX, startZ)
                && !isInsidePlanet(startX + 15, startZ)
                && !isInsidePlanet(startX, startZ + 15)
                && !isInsidePlanet(startX + 15, startZ + 15)) {
            return;
        }

        long chunkSeed = PlanetNoise.mix64(config.planetSeed() ^ (cp.x * 341873128712L) ^ (cp.z * 132897987541L));
        Random rng = new Random(chunkSeed);
        List<Block> ores = config.primaryOres();
        int veins = Math.round(65 * config.oreMultiplier());

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < veins; i++) {
            int wx = startX + rng.nextInt(16);
            int wz = startZ + rng.nextInt(16);
            if (!isInsidePlanet(wx, wz)) {
                continue;
            }
            int maxY = Math.max(-48, sampleSurfaceHeight(wx, wz) - 2);
            int y = -58 + rng.nextInt(Math.max(1, maxY + 58));

            Block ore = ores.get(rng.nextInt(ores.size()));
            BlockState oreState = ore.defaultBlockState();
            int veinSize = 10 + rng.nextInt(13);
            int ox = wx;
            int oy = y;
            int oz = wz;
            for (int v = 0; v < veinSize; v++) {
                if (isInsidePlanet(ox, oz) && oy > level.getMinBuildHeight()) {
                    pos.set(ox, oy, oz);
                    BlockState existing = level.getBlockState(pos);
                    if (!existing.isAir() && existing.getBlock() != Blocks.BEDROCK && existing.getFluidState().isEmpty()) {
                        level.setBlock(pos, oreState, 2);
                    }
                }
                ox += rng.nextInt(3) - 1;
                oy += rng.nextInt(3) - 1;
                oz += rng.nextInt(3) - 1;
            }
        }
    }

    @Override
    public int getSeaLevel() {
        return config.seaLevel();
    }

    @Override
    public int getMinY() {
        return -64;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        if (!isInsidePlanet(x, z)) {
            return level.getMinBuildHeight();
        }
        int h = sampleSurfaceHeight(x, z);
        if (config.archetype().hasFluid() && type.isOpaque().negate().test(Blocks.WATER.defaultBlockState())) {
            return Math.max(h, config.seaLevel());
        }
        return h + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor height, RandomState random) {
        int minY = height.getMinBuildHeight();
        int totalHeight = height.getHeight();
        BlockState[] states = new BlockState[totalHeight];
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int i = 0; i < totalHeight; i++) {
            states[i] = air;
        }
        if (isInsidePlanet(x, z)) {
            int topY = sampleSurfaceHeight(x, z);
            PlanetArchetype arch = config.archetype();
            for (int y = minY; y <= topY && (y - minY) < totalHeight; y++) {
                int idx = y - minY;
                if (y == minY) {
                    states[idx] = Blocks.BEDROCK.defaultBlockState();
                } else if (y == topY) {
                    states[idx] = config.surfaceBlock().defaultBlockState();
                } else if (y >= topY - 4) {
                    states[idx] = config.subsurfaceBlock().defaultBlockState();
                } else {
                    states[idx] = config.deepBlock().defaultBlockState();
                }
            }
        }
        return new NoiseColumn(minY, states);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        info.add("Planet: " + config.name() + " (#" + config.planetId() + ")");
        info.add("Archetype: " + config.archetype().displayName() + " | Size: " + config.sizeBlocks() + "x" + config.sizeBlocks() + " | Gravity: " + config.gravity() + "g");
    }
}
