package com.mark.planetcraft.planet;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.harvest.PlanetHarvestData;
import com.mark.planetcraft.network.SyncPlanetDimensionPayload;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/**
 * Creates, registers, and manages dynamic seed-defined planet dimensions at runtime.
 */
public final class PlanetDimensionManager {
    private static final ChunkProgressListener NOOP_PROGRESS_LISTENER = new ChunkProgressListener() {
        @Override public void updateSpawnPos(ChunkPos center) {}
        @Override public void onStatusChange(ChunkPos chunkPosition, @Nullable ChunkStatus newStatus) {}
        @Override public void start() {}
        @Override public void stop() {}
    };

    private PlanetDimensionManager() {
    }

    public static ResourceKey<Level> getDimensionKey(long planetId) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(PlanetCraftMod.MODID, "planet_" + Long.toUnsignedString(planetId)));
    }

    public static boolean isPlanetLevel(Level level) {
        ResourceLocation id = level.dimension().location();
        return id.getNamespace().equals(PlanetCraftMod.MODID) && id.getPath().startsWith("planet_");
    }

    @Nullable
    public static PlanetConfig getConfigForLevel(ServerLevel level) {
        ResourceLocation id = level.dimension().location();
        if (!id.getNamespace().equals(PlanetCraftMod.MODID) || !id.getPath().startsWith("planet_")) {
            return null;
        }
        try {
            long planetId = Long.parseUnsignedLong(id.getPath().substring("planet_".length()));
            long worldSeed = level.getServer().getWorldData().worldGenOptions().seed();
            return PlanetConfig.fromWorldSeed(worldSeed, planetId);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static ServerLevel getOrCreatePlanet(MinecraftServer server, long planetId) {
        ResourceKey<Level> levelKey = getDimensionKey(planetId);
        ServerLevel existing = server.getLevel(levelKey);
        if (existing != null) {
            return existing;
        }

        long worldSeed = server.getWorldData().worldGenOptions().seed();
        PlanetConfig config = PlanetConfig.fromWorldSeed(worldSeed, planetId);
        RegistryAccess registries = server.registryAccess();

        Holder<DimensionType> dimType = registries.registryOrThrow(Registries.DIMENSION_TYPE)
                .getHolder(config.archetype().dimensionTypeKey())
                .orElseGet(() -> registries.registryOrThrow(Registries.DIMENSION_TYPE).getHolderOrThrow(net.minecraft.world.level.dimension.BuiltinDimensionTypes.OVERWORLD));

        Holder<Biome> biome = registries.registryOrThrow(Registries.BIOME)
                .getHolder(config.archetype().biomeKey())
                .orElseGet(() -> registries.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS));

        PlanetChunkGenerator generator = new PlanetChunkGenerator(new FixedBiomeSource(biome), worldSeed, planetId);
        generator.setHarvestData(PlanetHarvestData.get(server, planetId));
        LevelStem stem = new LevelStem(dimType, generator);

        LevelStorageSource.LevelStorageAccess storageSource = ObfuscationReflectionHelper.getPrivateValue(MinecraftServer.class, server, "storageSource");
        DerivedLevelData derivedData = new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData());

        ServerLevel newLevel = new ServerLevel(
                server,
                Util.backgroundExecutor(),
                storageSource,
                derivedData,
                levelKey,
                stem,
                NOOP_PROGRESS_LISTENER,
                false,
                BiomeManager.obfuscateSeed(config.planetSeed()),
                List.of(),
                false,
                null
        );

        newLevel.getWorldBorder().setCenter(0.0, 0.0);
        newLevel.getWorldBorder().setSize(config.sizeBlocks());

        Map<ResourceKey<Level>, ServerLevel> map = server.forgeGetWorldMap();
        map.put(levelKey, newLevel);
        server.markWorldsDirty();

        NeoForge.EVENT_BUS.post(new LevelEvent.Load(newLevel));
        PlanetSavedData.get(server.overworld()).addPlanet(planetId);

        if (!server.getPlayerList().getPlayers().isEmpty()) {
            PacketDistributor.sendToAllPlayers(new SyncPlanetDimensionPayload(levelKey.location()));
        }

        PlanetCraftMod.LOGGER.info("Generated planet dimension {} ({}, {}x{} blocks, {}g)",
                levelKey.location(), config.name(), config.sizeBlocks(), config.sizeBlocks(), config.gravity());
        return newLevel;
    }

    public static boolean isDestroyed(MinecraftServer server, long planetId) {
        return PlanetSavedData.get(server.overworld()).isDestroyed(planetId);
    }

    /** A generator for the planet as the seed defines it, without creating its dimension. */
    public static PlanetChunkGenerator createGenerator(MinecraftServer server, long planetId) {
        long worldSeed = server.getWorldData().worldGenOptions().seed();
        Holder<Biome> biome = server.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS);
        return new PlanetChunkGenerator(new FixedBiomeSource(biome), worldSeed, planetId);
    }

    public static void teleportToPlanet(ServerPlayer player, long planetId) {
        MinecraftServer server = player.server;
        if (isDestroyed(server, planetId)) {
            player.sendSystemMessage(Component.translatable("planetcraft.planet.destroyed"));
            return;
        }
        ServerLevel target = getOrCreatePlanet(server, planetId);

        int spawnX = 0;
        int spawnZ = 0;
        int spawnY = 80;
        if (target.getChunkSource().getGenerator() instanceof PlanetChunkGenerator planetGen) {
            spawnY = planetGen.sampleSurfaceHeight(spawnX, spawnZ);
            if (planetGen.getConfig().archetype().hasFluid()) {
                spawnY = Math.max(spawnY, planetGen.getSeaLevel());
            }
            spawnY += 2;
        }

        // The chunk may hold something else than the generator says (built, or generated by an older version)
        while (spawnY < target.getMaxBuildHeight() - 2
                && (!target.getBlockState(new BlockPos(spawnX, spawnY, spawnZ)).getCollisionShape(target, new BlockPos(spawnX, spawnY, spawnZ)).isEmpty()
                || !target.getBlockState(new BlockPos(spawnX, spawnY + 1, spawnZ)).getCollisionShape(target, new BlockPos(spawnX, spawnY + 1, spawnZ)).isEmpty())) {
            spawnY++;
        }

        // Ensure a safe landing pad if fluid is at spawn
        BlockPos feet = new BlockPos(spawnX, spawnY - 1, spawnZ);
        BlockState below = target.getBlockState(feet);
        if (below.isAir() || !below.getFluidState().isEmpty()) {
            target.setBlockAndUpdate(feet, Blocks.STONE_BRICKS.defaultBlockState());
        }

        player.teleportTo(target, spawnX + 0.5, spawnY + 0.1, spawnZ + 0.5, player.getYRot(), player.getXRot());
    }

    public static void teleportToOverworld(ServerPlayer player) {
        ServerLevel overworld = player.server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, player.getYRot(), player.getXRot());
    }
}
