package com.mark.planetcraft.block;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.item.PlanetDataCardItem;
import com.mark.planetcraft.item.ProbeSondeItem;
import com.mark.planetcraft.item.SatelliteItem;
import com.mark.planetcraft.menu.LaunchPadMenu;
import com.mark.planetcraft.network.SyncScannedPlanetsPayload;
import com.mark.planetcraft.planet.PlanetConfig;
import com.mark.planetcraft.planet.PlanetSavedData;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;

/**
 * Stores FE energy, charges the inserted Scanner Satellite, and executes
 * satellite + probe sonde scans onto PlanetSavedData.
 */
public class LaunchPadBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_SATELLITE = 0;
    public static final int SLOT_PROBE = 1;
    public static final int SLOT_CARD = 2;

    private final ItemStackHandler inventory = new ItemStackHandler(3) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return switch (slot) {
                case SLOT_SATELLITE -> stack.getItem() instanceof SatelliteItem;
                case SLOT_PROBE -> stack.getItem() instanceof ProbeSondeItem;
                case SLOT_CARD -> stack.getItem() instanceof PlanetDataCardItem;
                default -> false;
            };
        }
    };

    private final EnergyStorage energyStorage = new EnergyStorage(4_000_000, 250_000, 250_000) {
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
                case 2 -> getSatelliteEnergy();
                case 3 -> getSatelliteMaxEnergy();
                case 4 -> getAvailableRangeLy();
                case 5 -> getProbeDepth();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return 6;
        }
    };

    public LaunchPadBlockEntity(BlockPos pos, BlockState state) {
        super(PlanetCraftMod.LAUNCH_PAD_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LaunchPadBlockEntity be) {
        ItemStack satStack = be.inventory.getStackInSlot(SLOT_SATELLITE);
        if (satStack.getItem() instanceof SatelliteItem sat && be.energyStorage.getEnergyStored() > 0) {
            IEnergyStorage satEnergy = sat.createEnergyStorage(satStack);
            int maxTransfer = Math.min(be.energyStorage.getEnergyStored(), 100_000);
            int accepted = satEnergy.receiveEnergy(maxTransfer, false);
            if (accepted > 0) {
                be.energyStorage.extractEnergy(accepted, false);
                be.setChanged();
            }
        }
    }

    public int getSatelliteEnergy() {
        ItemStack sat = inventory.getStackInSlot(SLOT_SATELLITE);
        return sat.getItem() instanceof SatelliteItem ? SatelliteItem.getEnergy(sat) : 0;
    }

    public int getSatelliteMaxEnergy() {
        ItemStack sat = inventory.getStackInSlot(SLOT_SATELLITE);
        return sat.getItem() instanceof SatelliteItem s ? s.getMaxEnergy() : 0;
    }

    public int getAvailableRangeLy() {
        ItemStack sat = inventory.getStackInSlot(SLOT_SATELLITE);
        return sat.getItem() instanceof SatelliteItem s ? s.getAvailableRangeLy(sat) : 0;
    }

    public int getProbeDepth() {
        ItemStack probe = inventory.getStackInSlot(SLOT_PROBE);
        return probe.getItem() instanceof ProbeSondeItem p ? p.getScanDepth() : 0;
    }

    public void performScan(ServerPlayer player, int gx, int gz) {
        ItemStack satStack = inventory.getStackInSlot(SLOT_SATELLITE);
        if (!(satStack.getItem() instanceof SatelliteItem sat)) {
            player.sendSystemMessage(Component.literal("Insert a Scanner Satellite first!").withStyle(ChatFormatting.RED));
            return;
        }
        int availRange = sat.getAvailableRangeLy(satStack);
        if (availRange < 120) {
            player.sendSystemMessage(Component.literal("Satellite needs more FE charge to scan!").withStyle(ChatFormatting.RED));
            return;
        }

        long worldSeed = player.server.getWorldData().worldGenOptions().seed();
        int maxSector = (int) Math.ceil(availRange / 120.0);
        // The satellite starts from the planet the pad stands on
        PlanetConfig.Origin origin = PlanetConfig.Origin.of(level.dimension().location());
        java.util.List<PlanetConfig> candidates = new java.util.ArrayList<>();
        for (int sx = origin.gx() - maxSector; sx <= origin.gx() + maxSector; sx++) {
            for (int sz = origin.gz() - maxSector; sz <= origin.gz() + maxSector; sz++) {
                if (!PlanetConfig.hasPlanetAt(worldSeed, sx, sz)
                        || PlanetSavedData.get(player.server.overworld()).isDestroyed(PlanetConfig.idFromSector(sx, sz))) continue;
                PlanetConfig cfg = PlanetConfig.fromSector(worldSeed, sx, sz);
                if (cfg.distanceFrom(origin) <= availRange) {
                    candidates.add(cfg);
                }
            }
        }
        candidates.sort(java.util.Comparator.comparingInt((PlanetConfig c) -> c.distanceFrom(origin)));

        int probeDepth = getProbeDepth();
        PlanetSavedData saved = PlanetSavedData.get(player.server.overworld());
        IEnergyStorage satEnergy = sat.createEnergyStorage(satStack);

        int newlyDiscovered = 0;
        int newlyProbed = 0;
        boolean outOfEnergy = false;

        for (PlanetConfig cfg : candidates) {
            Integer existingDepth = saved.getScannedPlanets().get(cfg.planetId());
            if (existingDepth != null && existingDepth >= probeDepth) {
                continue;
            }
            int cost = Math.max(500, cfg.distanceFrom(origin) * 50);
            if (satEnergy.getEnergyStored() < cost) {
                outOfEnergy = true;
                break;
            }
            satEnergy.extractEnergy(cost, false);
            saved.recordScan(cfg.planetId(), probeDepth);
            if (existingDepth == null) {
                newlyDiscovered++;
            } else {
                newlyProbed++;
            }
        }

        if (newlyDiscovered == 0 && newlyProbed == 0) {
            if (outOfEnergy) {
                player.sendSystemMessage(Component.literal("Not enough satellite FE to scan further planets in range.").withStyle(ChatFormatting.RED));
            } else {
                player.sendSystemMessage(Component.literal(String.format(
                        "All planets within %,d LY are already scanned at this probe depth.", availRange))
                        .withStyle(ChatFormatting.YELLOW));
            }
            return;
        }

        // Consume the single-use satellite (and probe sonde if used) on a successful launch
        satStack.shrink(1);
        if (satStack.isEmpty()) {
            inventory.setStackInSlot(SLOT_SATELLITE, ItemStack.EMPTY);
        }
        if (probeDepth > 0) {
            ItemStack probeStack = inventory.getStackInSlot(SLOT_PROBE);
            if (!probeStack.isEmpty()) {
                probeStack.shrink(1);
                if (probeStack.isEmpty()) {
                    inventory.setStackInSlot(SLOT_PROBE, ItemStack.EMPTY);
                }
            }
        }

        PacketDistributor.sendToAllPlayers(SyncScannedPlanetsPayload.fromMap(worldSeed, saved.getScannedPlanets()));
        String msg = String.format("Satellite launched (%,d LY): %d new planet(s) discovered", availRange, newlyDiscovered);
        if (newlyProbed > 0) {
            msg += String.format(", %d updated (%dm probe)", newlyProbed, probeDepth);
        }
        if (outOfEnergy) {
            msg += " (stopped early: low FE)";
        }
        player.sendSystemMessage(Component.literal(msg + ".").withStyle(ChatFormatting.AQUA));
        setChanged();
    }

    public void bindDataCard(ServerPlayer player, long planetId, boolean bindOverworld) {
        ItemStack card = inventory.getStackInSlot(SLOT_CARD);
        if (!(card.getItem() instanceof PlanetDataCardItem)) {
            player.sendSystemMessage(Component.literal("Insert a Planet Data Card in the card slot first!").withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (bindOverworld) {
            PlanetDataCardItem.setOverworld(card);
            player.sendSystemMessage(Component.literal("Data Card bound to Overworld (Home).").withStyle(ChatFormatting.GREEN));
        } else {
            long worldSeed = player.server.getWorldData().worldGenOptions().seed();
            PlanetConfig config = PlanetConfig.fromWorldSeed(worldSeed, planetId);
            PlanetDataCardItem.setTargetPlanet(card, config);
            player.sendSystemMessage(Component.literal("Data Card bound to " + config.name() + "!").withStyle(ChatFormatting.AQUA));
        }
        setChanged();
    }

    public ItemStackHandler getInventory() { return inventory; }
    public EnergyStorage getEnergyStorage() { return energyStorage; }
    public ContainerData getDataAccess() { return dataAccess; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.putInt("Energy", energyStorage.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
        if (tag.contains("Energy")) {
            // Restore directly: receiveEnergy would cap this at the per-transfer limit
            energyStorage.deserializeNBT(registries, tag.get("Energy"));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.planetcraft.launch_pad");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new LaunchPadMenu(containerId, playerInv, this, dataAccess);
    }
}
