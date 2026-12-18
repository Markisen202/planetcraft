package com.mark.planetcraft.block;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.item.PlanetDataCardItem;
import com.mark.planetcraft.item.SpaceSuitItem;
import com.mark.planetcraft.planet.PlanetConfig;
import com.mark.planetcraft.planet.PlanetDimensionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;

import java.util.OptionalLong;

/**
 * Stores a single bound planet (or Overworld) and FE energy for warping.
 */
public class WarpPadBlockEntity extends BlockEntity {
    private boolean hasTarget = false;
    private boolean targetOverworld = false;
    private long targetPlanetId = 0L;

    private final EnergyStorage energyStorage = new EnergyStorage(10_000_000, 500_000, 500_000) {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int res = super.receiveEnergy(toReceive, simulate);
            if (res > 0 && !simulate) setChanged();
            return res;
        }
    };

    public WarpPadBlockEntity(BlockPos pos, BlockState state) {
        super(PlanetCraftMod.WARP_PAD_BE.get(), pos, state);
    }

    public EnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    public void bindFromCard(ServerPlayer player, ItemStack card) {
        if (PlanetDataCardItem.isOverworld(card)) {
            this.hasTarget = true;
            this.targetOverworld = true;
            this.targetPlanetId = 0L;
            setChanged();
            player.sendSystemMessage(Component.literal(String.format("Warp Pad bound to Overworld (Home). Cost: %,d FE.",
                    PlanetConfig.homeWarpCost(origin()))).withStyle(ChatFormatting.GREEN));
            return;
        }
        OptionalLong id = PlanetDataCardItem.getPlanetId(card);
        if (id.isEmpty()) {
            player.sendSystemMessage(Component.literal("Data Card is empty!").withStyle(ChatFormatting.RED));
            return;
        }
        this.hasTarget = true;
        this.targetOverworld = false;
        this.targetPlanetId = id.getAsLong();
        setChanged();

        long seed = player.server.getWorldData().worldGenOptions().seed();
        PlanetConfig cfg = PlanetConfig.fromWorldSeed(seed, targetPlanetId);
        player.sendSystemMessage(Component.literal(String.format(
                "Warp Pad bound to %s (%,d LY | Cost: %,d FE).",
                cfg.name(), cfg.distanceFrom(origin()), cfg.warpEnergyCost(origin()))).withStyle(ChatFormatting.AQUA));
    }

    private PlanetConfig.Origin origin() {
        return PlanetConfig.Origin.of(level.dimension().location());
    }

    public void tryWarp(ServerPlayer player) {
        if (!hasTarget) {
            player.sendSystemMessage(Component.literal("Unbound Warp Pad! Right-click with a Planet Data Card. (Stored: "
                    + String.format("%,d FE)", energyStorage.getEnergyStored())).withStyle(ChatFormatting.YELLOW));
            return;
        }

        if (targetOverworld) {
            int cost = PlanetConfig.homeWarpCost(origin());
            if (energyStorage.getEnergyStored() < cost) {
                player.sendSystemMessage(Component.literal(String.format("Need %,d FE to return to Overworld (Stored: %,d FE).",
                        cost, energyStorage.getEnergyStored())).withStyle(ChatFormatting.RED));
                return;
            }
            energyStorage.extractEnergy(cost, false);
            setChanged();
            PlanetDimensionManager.teleportToOverworld(player);
            player.sendSystemMessage(Component.literal("Warped to Overworld.").withStyle(ChatFormatting.GREEN));
            return;
        }

        long seed = player.server.getWorldData().worldGenOptions().seed();
        if (PlanetDimensionManager.isDestroyed(player.server, targetPlanetId)) {
            player.sendSystemMessage(Component.translatable("planetcraft.planet.destroyed").withStyle(ChatFormatting.RED));
            return;
        }
        PlanetConfig cfg = PlanetConfig.fromWorldSeed(seed, targetPlanetId);
        int cost = cfg.warpEnergyCost(origin());

        if (energyStorage.getEnergyStored() < cost) {
            player.sendSystemMessage(Component.literal(String.format("Insufficient FE! Need %,d FE for %s (Stored: %,d FE).",
                    cost, cfg.name(), energyStorage.getEnergyStored())).withStyle(ChatFormatting.RED));
            return;
        }

        if (!player.isCreative() && !player.isSpectator()) {
            boolean missingOxy = !cfg.archetype().breathable() && !SpaceSuitItem.hasOxygenProtection(player);
            boolean missingTherm = cfg.isExtremeTemp() && !SpaceSuitItem.hasThermalProtection(player);
            boolean missingGrav = (cfg.tier() == 3 && !SpaceSuitItem.hasGravityProtection(player, 1))
                    || (cfg.tier() == 4 && !SpaceSuitItem.hasGravityProtection(player, 2));
            boolean missingRad = cfg.isIrradiated() && !SpaceSuitItem.hasRadiationProtection(player);
            if (missingOxy || missingTherm || missingGrav || missingRad) {
                player.sendSystemMessage(Component.literal("Warning: Your suit lacks full protection for " + cfg.name() + "!")
                        .withStyle(ChatFormatting.YELLOW));
            }
        }

        energyStorage.extractEnergy(cost, false);
        setChanged();
        PlanetDimensionManager.teleportToPlanet(player, targetPlanetId);
        player.sendSystemMessage(Component.literal("Warped to " + cfg.name() + "!").withStyle(ChatFormatting.AQUA));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("HasTarget", hasTarget);
        tag.putBoolean("TargetOverworld", targetOverworld);
        tag.putLong("TargetPlanetId", targetPlanetId);
        tag.putInt("Energy", energyStorage.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        hasTarget = tag.getBoolean("HasTarget");
        targetOverworld = tag.getBoolean("TargetOverworld");
        targetPlanetId = tag.getLong("TargetPlanetId");
        if (tag.contains("Energy")) {
            // Restore directly: receiveEnergy would cap this at the per-transfer limit
            energyStorage.deserializeNBT(registries, tag.get("Energy"));
        }
    }
}
