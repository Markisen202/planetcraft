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
            int cost = 5_000;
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
        PlanetConfig cfg = PlanetConfig.fromWorldSeed(seed, planetId);
        int cost = cfg.warpEnergyCost();

        if (energyStorage.getEnergyStored() < cost) {
            player.sendSystemMessage(Component.literal(String.format("Insufficient FE! Need %,d FE for %s (Stored: %,d FE).",
                    cost, cfg.name(), energyStorage.getEnergyStored())).withStyle(ChatFormatting.RED));
            return;
        }

        if (!cfg.archetype().breathable() && !SpaceSuitItem.hasOxygenProtection(player)) {
            player.sendSystemMessage(Component.literal("Blocked: " + cfg.name() + " is unbreathable. Equip upgraded Space Suit or MekaSuit!")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        if (cfg.isExtremeTemp() && !SpaceSuitItem.hasThermalProtection(player)) {
            player.sendSystemMessage(Component.literal("Blocked: " + cfg.name() + " has extreme temperature (" + cfg.temperatureC()
                    + "°C). Equip upgraded Space Suit or MekaSuit!").withStyle(ChatFormatting.RED));
            return;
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
            energyStorage.receiveEnergy(tag.getInt("Energy"), false);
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
