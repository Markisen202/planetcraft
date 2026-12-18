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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Handles planet persistence, client syncing, per-planet gravity, fall damage,
 * and oxygen/thermal/gravity/radiation hazards. Creative & Spectator modes negate all issues.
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
    public static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel serverLevel)) return;
        PlanetConfig cfg = PlanetDimensionManager.getConfigForLevel(serverLevel);
        if (cfg != null && cfg.tier() == 1) {
            // T1 (<16k): Low-gravity worlds have no fall damage
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        SpaceSuitItem.updateSeal(player);
        PlanetConfig cfg = PlanetDimensionManager.getConfigForLevel(player.serverLevel());
        PlanetRadiation.update(player, cfg);

        // Creative and Spectator modes negate all planetary issues
        if (player.isCreative() || player.isSpectator()) {
            AttributeInstance gravityAttr = player.getAttribute(Attributes.GRAVITY);
            if (gravityAttr != null && gravityAttr.hasModifier(GRAVITY_MODIFIER_ID)) {
                gravityAttr.removeModifier(GRAVITY_MODIFIER_ID);
            }
            return;
        }

        if (cfg == null) return;

        // Ensure survival players have planet gravity applied if they switched out of creative
        if (player.tickCount % 20 == 0) {
            AttributeInstance gravityAttr = player.getAttribute(Attributes.GRAVITY);
            if (gravityAttr != null && !gravityAttr.hasModifier(GRAVITY_MODIFIER_ID) && Math.abs(cfg.gravity() - 1.0) > 0.01) {
                applyPlanetGravity(player, player.serverLevel());
            }
        }

        Component warning = null;

        // 1. Oxygen hazard: unbreathable planets drain air and drown the player
        if (!cfg.archetype().breathable() && !SpaceSuitItem.hasOxygenProtection(player)) {
            if (player.getAirSupply() > 0) {
                player.setAirSupply(Math.max(0, player.getAirSupply() - 6));
            }
            if (player.getAirSupply() <= 0 && player.tickCount % 20 == 0) {
                player.hurt(player.damageSources().drown(), 2.0f);
            }
            warning = Component.literal("No Oxygen! You are drowning — Oxygen Module required.")
                    .withStyle(ChatFormatting.RED);
        }

        // 2. Thermal hazard: hot planets burn, cold planets freeze
        if (cfg.isExtremeTemp() && !SpaceSuitItem.hasThermalProtection(player)) {
            if (cfg.isHot()) {
                if (player.tickCount % 20 == 0) {
                    player.igniteForSeconds(3);
                }
                if (player.tickCount % 40 == 0) {
                    player.hurt(player.damageSources().onFire(), 2.0f);
                }
                if (warning == null) {
                    warning = Component.literal("Extreme Heat (" + cfg.temperatureC() + "°C)! You are burning — Thermal Regulator required.")
                            .withStyle(ChatFormatting.GOLD);
                }
            } else {
                player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze() + 20, player.getTicksFrozen() + 6));
                if (player.tickCount % 40 == 0) {
                    player.hurt(player.damageSources().freeze(), 2.0f);
                }
                if (warning == null) {
                    warning = Component.literal("Extreme Cold (" + cfg.temperatureC() + "°C)! Thermal Regulator required.")
                            .withStyle(ChatFormatting.AQUA);
                }
            }
        }

        // 3. Gravity hazard: T3 causes Slowness + Hunger; T4 causes Crushing Damage
        if (cfg.tier() == 3 && !SpaceSuitItem.hasGravityProtection(player, 1)) {
            if (player.tickCount % 20 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 1, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 50, 1, true, false, true));
            }
            if (warning == null) {
                warning = Component.literal("Heavy Gravity (T3)! Gravitational Stabilizer T1+ required.")
                        .withStyle(ChatFormatting.YELLOW);
            }
        } else if (cfg.tier() == 4 && !SpaceSuitItem.hasGravityProtection(player, 2)) {
            if (player.tickCount % 20 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2, true, false, true));
                player.hurt(player.damageSources().cramming(), 3.0f);
            }
            if (warning == null) {
                warning = Component.literal("Crushing Gravity (T4)! Gravitational Stabilizer T2 required.")
                        .withStyle(ChatFormatting.DARK_RED);
            }
        }

        // 4. Radiation hazard: Mekanism radiation (see PlanetRadiation); potion effects only if that is off
        if (cfg.isIrradiated() && !SpaceSuitItem.hasRadiationProtection(player)) {
            if (!PlanetRadiation.isAvailable() && player.tickCount % 20 == 0) {
                player.addEffect(new MobEffectInstance(MobEffects.WITHER, 50, 0, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.POISON, 50, 0, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 50, 1, true, false, true));
            }
            if (warning == null) {
                warning = Component.literal("High Radiation! Radiation Shielding required.")
                        .withStyle(ChatFormatting.GREEN);
            }
        }

        if (warning != null && player.tickCount % 20 == 0) {
            player.displayClientMessage(warning, true);
        }
    }

    private static void applyPlanetGravity(LivingEntity entity, ServerLevel level) {
        AttributeInstance gravityAttr = entity.getAttribute(Attributes.GRAVITY);
        if (gravityAttr == null) return;
        gravityAttr.removeModifier(GRAVITY_MODIFIER_ID);

        if (entity instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return;
        }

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
