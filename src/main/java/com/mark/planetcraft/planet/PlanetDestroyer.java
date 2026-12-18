package com.mark.planetcraft.planet;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.network.SyncScannedPlanetsPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.apache.commons.io.FileUtils;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Removes a consumed planet: from the star map at once, its dimension and files after the tick. */
@EventBusSubscriber(modid = PlanetCraftMod.MODID)
public final class PlanetDestroyer {
    private static final List<Long> PENDING = new ArrayList<>();

    private PlanetDestroyer() {
    }

    public static void destroy(MinecraftServer server, long planetId) {
        PlanetSavedData data = PlanetSavedData.get(server.overworld());
        data.destroy(planetId);
        PacketDistributor.sendToAllPlayers(SyncScannedPlanetsPayload.fromMap(
                server.getWorldData().worldGenOptions().seed(), data.getScannedPlanets()));
        // Levels are being ticked right now, so the dimension goes at the end of the tick
        PENDING.add(planetId);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        PENDING.forEach(planetId -> remove(event.getServer(), planetId));
        PENDING.clear();
    }

    /** Finishes removals that a crash or shutdown interrupted. */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        PENDING.clear();
        PlanetSavedData.get(event.getServer().overworld()).getDestroyedPlanets()
                .forEach(planetId -> remove(event.getServer(), planetId));
    }

    private static void remove(MinecraftServer server, long planetId) {
        ResourceKey<Level> key = PlanetDimensionManager.getDimensionKey(planetId);
        ServerLevel level = server.getLevel(key);
        if (level != null) {
            for (ServerPlayer player : List.copyOf(level.players())) {
                PlanetDimensionManager.teleportToOverworld(player);
            }
            NeoForge.EVENT_BUS.post(new LevelEvent.Unload(level));
            server.forgeGetWorldMap().remove(key);
            server.markWorldsDirty();
            try {
                level.close();
            } catch (IOException e) {
                PlanetCraftMod.LOGGER.error("Could not close {}", key.location(), e);
            }
        }
        // Only ever this planet's own folder below dimensions/planetcraft
        File folder = server.getWorldPath(LevelResource.ROOT)
                .resolve("dimensions").resolve(key.location().getNamespace()).resolve(key.location().getPath()).toFile();
        if (!folder.isDirectory()) return;
        try {
            FileUtils.deleteDirectory(folder);
            PlanetCraftMod.LOGGER.info("Deleted destroyed planet {}", key.location());
        } catch (IOException e) {
            PlanetCraftMod.LOGGER.error("Could not delete {}", folder, e);
        }
    }
}
