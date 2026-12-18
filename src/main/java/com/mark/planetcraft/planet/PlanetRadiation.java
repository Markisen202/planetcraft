package com.mark.planetcraft.planet;

import com.mark.planetcraft.PlanetCraftMod;
import mekanism.api.radiation.IRadiationManager;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Makes irradiated planets radioactive in Mekanism's sense: a radiation source follows every
 * survival player there, so Geiger counters, dosimeters, dose damage and shielding all work as
 * they do next to nuclear waste.
 */
@EventBusSubscriber(modid = PlanetCraftMod.MODID)
public final class PlanetRadiation {
    /** Environmental radiation in Sv/h by planet tier. */
    private static final double TIER_3_LEVEL = 5.0;
    private static final double TIER_4_LEVEL = 20.0;

    /** Where each player's source currently is. */
    private static final Map<UUID, GlobalPos> SOURCES = new HashMap<>();

    private PlanetRadiation() {
    }

    /** False when radiation is switched off in Mekanism's config. */
    public static boolean isAvailable() {
        return IRadiationManager.INSTANCE.isRadiationEnabled();
    }

    /** Call every tick; {@code config} is null outside planets. */
    public static void update(ServerPlayer player, PlanetConfig config) {
        boolean radiate = config != null && config.isIrradiated() && isAvailable()
                && player.isAlive() && !player.isCreative() && !player.isSpectator();
        GlobalPos wanted = radiate ? GlobalPos.of(player.level().dimension(), player.blockPosition()) : null;
        GlobalPos current = SOURCES.get(player.getUUID());
        // Renewed now and then, because Mekanism lets sources decay
        if (wanted != null && wanted.equals(current) && player.tickCount % 100 != 0) return;

        remove(player);
        if (wanted != null) {
            IRadiationManager.INSTANCE.radiate(player.level(), wanted.pos(), config.tier() >= 4 ? TIER_4_LEVEL : TIER_3_LEVEL);
            SOURCES.put(player.getUUID(), wanted);
        }
    }

    private static void remove(ServerPlayer player) {
        GlobalPos pos = SOURCES.remove(player.getUUID());
        ServerLevel level = pos == null ? null : player.server.getLevel(pos.dimension());
        if (level != null) {
            IRadiationManager.INSTANCE.removeRadiationSource(level, pos.pos());
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            remove(player);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SOURCES.clear();
    }
}
