package com.mark.planetcraft.command;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.planet.PlanetConfig;
import com.mark.planetcraft.planet.PlanetDimensionManager;
import com.mark.planetcraft.planet.PlanetSavedData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Set;

/**
 * Provides /planet commands for inspecting, scanning, listing, and warping to sector planets.
 */
@EventBusSubscriber(modid = PlanetCraftMod.MODID)
public final class PlanetCommands {

    private PlanetCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("planet")
                .then(Commands.literal("info").executes(ctx -> {
                    CommandSourceStack src = ctx.getSource();
                    PlanetConfig config = PlanetDimensionManager.getConfigForLevel(src.getLevel());
                    if (config == null) {
                        src.sendSuccess(() -> Component.literal("You are on a non-PlanetCraft dimension.").withStyle(ChatFormatting.YELLOW), false);
                        return 0;
                    }
                    sendPlanetInfo(src, config);
                    return 1;
                }))
                .then(Commands.literal("scan")
                        .then(Commands.argument("gx", IntegerArgumentType.integer(-1000, 1000))
                                .then(Commands.argument("gz", IntegerArgumentType.integer(-1000, 1000))
                                        .executes(ctx -> {
                                            int gx = IntegerArgumentType.getInteger(ctx, "gx");
                                            int gz = IntegerArgumentType.getInteger(ctx, "gz");
                                            long seed = ctx.getSource().getServer().getWorldData().worldGenOptions().seed();
                                            sendPlanetInfo(ctx.getSource(), PlanetConfig.fromSector(seed, gx, gz));
                                            return 1;
                                        }))))
                .then(Commands.literal("tp")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.argument("gx", IntegerArgumentType.integer(-1000, 1000))
                                .then(Commands.argument("gz", IntegerArgumentType.integer(-1000, 1000))
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            int gx = IntegerArgumentType.getInteger(ctx, "gx");
                                            int gz = IntegerArgumentType.getInteger(ctx, "gz");
                                            PlanetDimensionManager.teleportToPlanet(player, PlanetConfig.idFromSector(gx, gz));
                                            return 1;
                                        }))))
                .then(Commands.literal("home").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    PlanetDimensionManager.teleportToOverworld(player);
                    return 1;
                }))
                .then(Commands.literal("list").executes(ctx -> {
                    CommandSourceStack src = ctx.getSource();
                    Set<Long> discovered = PlanetSavedData.get(src.getServer().overworld()).getDiscoveredPlanets();
                    if (discovered.isEmpty()) {
                        src.sendSuccess(() -> Component.literal("No planets visited yet.").withStyle(ChatFormatting.GRAY), false);
                        return 0;
                    }
                    long seed = src.getServer().getWorldData().worldGenOptions().seed();
                    src.sendSuccess(() -> Component.literal("Visited Planets (" + discovered.size() + "):").withStyle(ChatFormatting.AQUA), false);
                    for (long id : discovered) {
                        PlanetConfig cfg = PlanetConfig.fromWorldSeed(seed, id);
                        src.sendSuccess(() -> Component.literal(String.format(" - (%d,%d) %s [%s, %,dx%,d]",
                                cfg.gx(), cfg.gz(), cfg.name(), cfg.archetype().displayName(), cfg.sizeBlocks(), cfg.sizeBlocks())), false);
                    }
                    return discovered.size();
                }))
        );
    }

    private static void sendPlanetInfo(CommandSourceStack src, PlanetConfig cfg) {
        src.sendSuccess(() -> Component.literal(String.format(
                "%s (%d,%d) | T%d %s | %,dx%,d | %.2fg | %d°C | %s%s",
                cfg.name(), cfg.gx(), cfg.gz(), cfg.tier(), cfg.archetype().displayName(),
                cfg.sizeBlocks(), cfg.sizeBlocks(), cfg.gravity(), cfg.temperatureC(),
                cfg.archetype().gasComposition(),
                cfg.isIrradiated() ? " | IRRADIATED" : ""
        )).withStyle(ChatFormatting.AQUA), false);
    }
}
