package com.mark.planetcraft.block;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.item.SpaceSuitItem;
import com.mark.planetcraft.menu.UniversalWarpMenu;
import com.mark.planetcraft.planet.PlanetConfig;
import com.mark.planetcraft.planet.PlanetDimensionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;

import javax.annotation.Nullable;

/**
 * Endgame Universal Warp Pad BlockEntity with high-capacity FE storage.
 */
public class UniversalWarpPadBlockEntity extends BlockEntity implements MenuProvider {
    private final EnergyStorage energyStorage = new EnergyStorage(50_000_000, 2_000_000, 2_000_000) {
        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            int res = super.receiveEnergy(toReceive, simulate);
            if (res > 0 && !simulate) setChanged();
            return res;
        }
    };

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> energyStorage.getEnergyStored();
                case 1 -> energyStorage.getMaxEnergyStored();
                default -> 0;
            };
        }

        @Override public void set(int index, int value) {}
        @Override public int getCount() { return 2; }
    };

    public UniversalWarpPadBlockEntity(BlockPos pos, BlockState state) {
        super(PlanetCraftMod.UNIVERSAL_WARP_PAD_BE.get(), pos, state);
    }

    public EnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    public void warpPlayer(ServerPlayer player, long planetId, boolean toOverworld) {
        if (toOverworld) {
            int cost = PlanetConfig.homeWarpCost(PlanetConfig.Origin.of(level.dimension().location()));
            if (energyStorage.getEnergyStored() < cost) {
                player.sendSystemMessage(Component.literal(String.format("Need %,d FE to return to Overworld!", cost)).withStyle(ChatFormatting.RED));
                return;
            }
            energyStorage.extractEnergy(cost, false);
            setChanged();
            PlanetDimensionManager.teleportToOverworld(player);
            player.sendSystemMessage(Component.literal("Warped to Overworld.").withStyle(ChatFormatting.GREEN));
            return;
        }

        long seed = player.server.getWorldData().worldGenOptions().seed();
        if (PlanetDimensionManager.isDestroyed(player.server, planetId)) {
            player.sendSystemMessage(Component.translatable("planetcraft.planet.destroyed").withStyle(ChatFormatting.RED));
            return;
        }
        PlanetConfig cfg = PlanetConfig.fromWorldSeed(seed, planetId);
        int cost = cfg.warpEnergyCost(PlanetConfig.Origin.of(level.dimension().location()));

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
        PlanetDimensionManager.teleportToPlanet(player, planetId);
        player.sendSystemMessage(Component.literal("Universal Warp to " + cfg.name() + " complete!").withStyle(ChatFormatting.AQUA));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energyStorage.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Energy")) {
            // Restore directly: receiveEnergy would cap this at the per-transfer limit
            energyStorage.deserializeNBT(registries, tag.get("Energy"));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.planetcraft.universal_warp_pad");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new UniversalWarpMenu(containerId, playerInv, this, dataAccess);
    }
}
