package com.mark.planetcraft.planet;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.item.SpaceSuitItem;
import com.mark.planetcraft.network.SyncPlanetDimensionPayload;
import com.mark.planetcraft.network.SyncScannedPlanetsPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Handles planet persistence, client syncing, per-planet gravity, and oxygen/thermal hazards.
 */
@EventBusSubscriber(modid = PlanetCraftMod.MODID)
public final class PlanetEvents {

    private static final ResourceLocation GRAVITY_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(PlanetCraftMod.MODID, "planet_gravity");

    private PlanetEvents() {
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        PlanetSavedData data = PlanetSavedData.get(server.overworld());
        for (long planetId : data.getDiscoveredPlanets()) {
            PlanetDimensionManager.getOrCreatePlanet(server, planetId);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlanetSavedData data = PlanetSavedData.get(player.server.overworld());
            for (long planetId : data.getDiscoveredPlanets()) {
                ResourceLocation dimLoc = PlanetDimensionManager.getDimensionKey(planetId).location();
                PacketDistributor.sendToPlayer(player, new SyncPlanetDimensionPayload(dimLoc));
            }
            long seed = player.server.getWorldData().worldGenOptions().seed();
            PacketDistributor.sendToPlayer(player, SyncScannedPlanetsPayload.fromMap(seed, data.getScannedPlanets()));
            applyPlanetGravity(player, player.serverLevel());
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            applyPlanetGravity(player, player.serverLevel());
        }
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getLevel() instanceof ServerLevel serverLevel
                && event.getEntity() instanceof LivingEntity living) {
            applyPlanetGravity(living, serverLevel);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;
        if (player.tickCount % 40 != 0) return;

        PlanetConfig cfg = PlanetDimensionManager.getConfigForLevel(player.serverLevel());
        if (cfg == null) return;

        if (!cfg.archetype().breathable() && !SpaceSuitItem.hasOxygenProtection(player)) {
            player.hurt(player.damageSources().drown(), 2.0f);
            player.displayClientMessage(Component.literal("No Oxygen! Equip upgraded Space Suit or MekaSuit.")
                    .withStyle(ChatFormatting.RED), true);
        }

        if (cfg.isExtremeTemp() && !SpaceSuitItem.hasThermalProtection(player)) {
            player.hurt(cfg.temperatureC() > 50 ? player.damageSources().onFire() : player.damageSources().freeze(), 2.0f);
            player.displayClientMessage(Component.literal("Extreme Temperature (" + cfg.temperatureC() + "°C)! Thermal Regulator required.")
                    .withStyle(ChatFormatting.GOLD), true);
        }
    }

    private static void applyPlanetGravity(LivingEntity entity, ServerLevel level) {
        AttributeInstance gravityAttr = entity.getAttribute(Attributes.GRAVITY);
        if (gravityAttr == null) return;
        gravityAttr.removeModifier(GRAVITY_MODIFIER_ID);

        PlanetConfig config = PlanetDimensionManager.getConfigForLevel(level);
        if (config != null) {
            double delta = config.gravity() - 1.0;
            if (Math.abs(delta) > 0.01) {
                gravityAttr.addTransientModifier(new AttributeModifier(
                        GRAVITY_MODIFIER_ID,
                        delta,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                ));
            }
        }
    }
}
