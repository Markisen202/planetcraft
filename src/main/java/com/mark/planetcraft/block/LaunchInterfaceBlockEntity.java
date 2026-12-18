package com.mark.planetcraft.block;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageHelper;
import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.harvest.HarvesterType;
import com.mark.planetcraft.harvest.Harvesting;
import com.mark.planetcraft.harvest.PlanetHarvestData;
import com.mark.planetcraft.harvest.PlanetSurvey;
import com.mark.planetcraft.item.HarvesterItem;
import com.mark.planetcraft.item.PlanetDataCardItem;
import com.mark.planetcraft.menu.LaunchInterfaceMenu;
import com.mark.planetcraft.planet.PlanetConfig;
import com.mark.planetcraft.planet.PlanetDestroyer;
import com.mark.planetcraft.planet.PlanetDimensionManager;
import com.mark.planetcraft.planet.PlanetSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

import javax.annotation.Nullable;
import java.util.Iterator;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;

/**
 * Control screen and ME connection of an adjacent Harvester Launcher: picks the planet from
 * a data card, pulls the docked harvester's fuel from the network and sends the cargo into it.
 */
public class LaunchInterfaceBlockEntity extends NetworkBlockEntity implements MenuProvider {
    public static final int SLOT_CARD = 0;
    public static final int SLOT_FUEL = 1;

    private static final int SQUARE_CHUNKS = 16 * 16;
    private static final long COLLECT_NANOS_PER_TICK = 10_000_000; // a fifth of a tick

    private final ItemStackHandler inventory = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == SLOT_CARD ? stack.getItem() instanceof PlanetDataCardItem : stack.is(HarvesterType.URANIUM);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    private boolean running;
    private HarvesterStatus status = HarvesterStatus.STOPPED;
    private int progress; // permille of the current flight
    private int secondsLeft;
    private int cargoItems;
    private long minedColumns;
    @Nullable
    private HarvesterType harvester; // the docked one, which decides fuel and planets
    private int fuelNeeded; // for the flight that last failed for lack of fuel
    private int fuelStored;
    // A T4 harvester destroys the planet, so it takes two clicks and never repeats on its own
    private long armedUntil;
    private long armedPlanet;
    private boolean confirmed;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> status.ordinal();
                case 1 -> progress;
                case 2 -> running ? 1 : 0;
                case 3 -> cargoItems & 0x7FFF;
                // Container data travels as shorts
                case 4 -> (int) (minedColumns & 0x7FFF);
                case 5 -> (int) ((minedColumns >> 15) & 0x7FFF);
                case 6 -> secondsLeft;
                case 7 -> harvester == null ? 0 : harvester.ordinal() + 1;
                case 8 -> (cargoItems >> 15) & 0x7FFF;
                case 9 -> fuelNeeded & 0x7FFF;
                case 10 -> (fuelNeeded >> 15) & 0x7FFF;
                case 11 -> fuelStored & 0x7FFF;
                case 12 -> (fuelStored >> 15) & 0x7FFF;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() {
            return 13;
        }
    };

    public LaunchInterfaceBlockEntity(BlockPos pos, BlockState state) {
        super(PlanetCraftMod.LAUNCH_INTERFACE_BE.get(), pos, state);
    }

    public ItemStackHandler getInventory() { return inventory; }
    public HarvesterStatus getStatus() { return status; }

    public void setRunning(boolean value) {
        running = value;
        setChanged();
    }

    public void toggleRunning() {
        setRunning(!running);
    }

    /** The screen's button. */
    public void pressButton() {
        if (harvester == null || harvester.area() != HarvesterType.Area.PLANET) {
            toggleRunning();
            return;
        }
        OptionalLong planet = cardPlanet();
        if (status == HarvesterStatus.CONFIRM && planet.isPresent() && planet.getAsLong() == armedPlanet) {
            confirmed = true;
        } else if (status == HarvesterStatus.READY && planet.isPresent()) {
            armedPlanet = planet.getAsLong();
            armedUntil = level.getGameTime() + 200;
            status = HarvesterStatus.CONFIRM;
        }
    }

    private OptionalLong cardPlanet() {
        ItemStack card = inventory.getStackInSlot(SLOT_CARD);
        return card.getItem() instanceof PlanetDataCardItem ? PlanetDataCardItem.getPlanetId(card) : OptionalLong.empty();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LaunchInterfaceBlockEntity be) {
        be.tick(level.getServer());
    }

    private HarvesterLauncherBlockEntity findLauncher() {
        for (Direction dir : Direction.values()) {
            if (level.getBlockEntity(worldPosition.relative(dir)) instanceof HarvesterLauncherBlockEntity launcher) {
                return launcher;
            }
        }
        return null;
    }

    private void tick(MinecraftServer server) {
        HarvesterLauncherBlockEntity launcher = findLauncher();
        ItemStack docked = launcher == null ? ItemStack.EMPTY : launcher.getHarvester();
        harvester = HarvesterItem.typeOf(docked);
        if (level.getGameTime() % 20 == 0) storeUnusedFuel();
        progress = 0;
        secondsLeft = 0;
        cargoItems = 0;
        if (launcher == null) {
            status = HarvesterStatus.NO_LAUNCHER;
            return;
        }

        if (launcher.isDevouring()) {
            devour(server, launcher, docked);
            return;
        }

        if (launcher.isFlying()) {
            status = HarvesterStatus.FLYING;
            if (launcher.tickFlight()) {
                harvest(server, launcher);
                if (!launcher.getCargo().isEmpty()) unload(launcher);
                HarvesterItem.startCooldown(docked, level.getGameTime());
                launcher.setChanged();
            }
            int duration = Math.max(1, launcher.getFlightDuration());
            progress = (int) (1000L * (duration - launcher.getFlightTicks()) / duration);
            secondsLeft = seconds(launcher.getFlightTicks());
            return;
        }

        // Cargo is only left over when storage could not take it; nothing more is collected until it has
        if (launcher.getChunksLeft() > 0 && launcher.getCargo().isEmpty()) {
            collect(server, launcher);
            return;
        }

        int cooldown = HarvesterItem.cooldownLeft(docked, level.getGameTime());
        if (cooldown > 0) {
            secondsLeft = seconds(cooldown);
            progress = 1000 - (int) (1000L * cooldown / harvester.cooldownTicks());
        }

        cargoItems = cargoCount(launcher);
        if (harvester != null && harvester.area() == HarvesterType.Area.PLANET && launcher.getCargo().isEmpty()) {
            tickPlanetHarvester(server, launcher, cooldown);
            return;
        }

        // The rest talks to the network and only needs to happen once a second
        if (level.getGameTime() % 20 != 0) return;

        if (!launcher.getCargo().isEmpty()) {
            unload(launcher);
            if (!launcher.getCargo().isEmpty()) return;
        }
        if (launcher.getChunksLeft() > 0) return;
        if (harvester != null && harvester.area() == HarvesterType.Area.PLANET) {
            running = false;
            return; // see tickPlanetHarvester
        }
        if (!running) {
            if (status != HarvesterStatus.EXHAUSTED) status = HarvesterStatus.STOPPED;
            return;
        }
        if (harvester == null) {
            status = HarvesterStatus.NO_HARVESTER;
            return;
        }
        if (cooldown > 0) {
            status = HarvesterStatus.COOLDOWN;
            return;
        }
        OptionalLong planet = cardPlanet();
        if (planet.isEmpty()) {
            status = HarvesterStatus.NO_CARD;
            return;
        }
        if (PlanetDimensionManager.isDestroyed(server, planet.getAsLong())) {
            status = HarvesterStatus.DESTROYED;
            return;
        }
        if (!PlanetSavedData.get(server.overworld()).getScannedPlanets().containsKey(planet.getAsLong())) {
            status = HarvesterStatus.NOT_SCANNED;
            return;
        }
        PlanetConfig config = PlanetConfig.fromWorldSeed(server.getWorldData().worldGenOptions().seed(), planet.getAsLong());
        if (!harvester.canMine(config.tier())) {
            status = HarvesterStatus.WRONG_TIER;
            return;
        }
        int distance = config.distanceFrom(PlanetConfig.Origin.of(level.dimension().location()));
        long fuel = harvester.fuelFor(distance);
        if (!takeFuel(harvester, fuel)) {
            fuelNeeded = (int) Math.min(0x3FFFFFFF, fuel);
            fuelStored = (int) Math.min(0x3FFFFFFF, storedFuel(harvester));
            status = HarvesterStatus.NO_FUEL;
            return;
        }
        launcher.launch(planet.getAsLong(), distance * HarvesterLauncherBlockEntity.TICKS_PER_LY * harvester.flightFactor());
        status = HarvesterStatus.FLYING;
    }

    /** An idle T4: shows whether it could go, and goes once that was confirmed. */
    private void tickPlanetHarvester(MinecraftServer server, HarvesterLauncherBlockEntity launcher, int cooldown) {
        long time = level.getGameTime();
        boolean armed = status == HarvesterStatus.CONFIRM && time < armedUntil
                && cardPlanet().isPresent() && cardPlanet().getAsLong() == armedPlanet;
        if (confirmed) {
            confirmed = false;
            HarvesterStatus problem = planetProblem(server, cooldown);
            if (problem == HarvesterStatus.READY) {
                if (takeFuel(harvester, harvester.fuelFor(0))) {
                    launcher.devour(armedPlanet);
                    status = HarvesterStatus.DEVOURING;
                } else {
                    status = noFuel(harvester, harvester.fuelFor(0));
                }
            } else {
                status = problem;
            }
        } else if (!armed && (time % 20 == 0 || status == HarvesterStatus.CONFIRM)) {
            HarvesterStatus problem = planetProblem(server, cooldown);
            if (problem == HarvesterStatus.READY && storedFuel(harvester) < harvester.fuelFor(0)) {
                problem = noFuel(harvester, harvester.fuelFor(0));
            }
            status = problem;
        }
    }

    /** Why a T4 harvester cannot take the card's planet now, or READY. */
    private HarvesterStatus planetProblem(MinecraftServer server, int cooldown) {
        if (cooldown > 0) return HarvesterStatus.COOLDOWN;
        OptionalLong planet = cardPlanet();
        if (planet.isEmpty()) return HarvesterStatus.NO_CARD;
        long id = planet.getAsLong();
        if (PlanetDimensionManager.isDestroyed(server, id)) return HarvesterStatus.DESTROYED;
        if (!PlanetSavedData.get(server.overworld()).getScannedPlanets().containsKey(id)) return HarvesterStatus.NOT_SCANNED;
        // Nobody may be on it, and it cannot consume the ground the launcher stands on
        ServerLevel target = server.getLevel(PlanetDimensionManager.getDimensionKey(id));
        if (target != null && (target == level || !target.players().isEmpty())) return HarvesterStatus.ON_TARGET;
        if (!mainNode.isActive()) return HarvesterStatus.NO_NETWORK;
        if (racks().stream().noneMatch(StorageRackBlockEntity::hasCapacity)) return HarvesterStatus.NO_RACK;
        return HarvesterStatus.READY;
    }

    private HarvesterStatus noFuel(HarvesterType type, long needed) {
        fuelNeeded = (int) Math.min(0x3FFFFFFF, needed);
        fuelStored = (int) Math.min(0x3FFFFFFF, storedFuel(type));
        return HarvesterStatus.NO_FUEL;
    }

    /** One tick of a T4 inside its black hole: count the planet, destroy it, then pay it out. */
    private void devour(MinecraftServer server, HarvesterLauncherBlockEntity launcher, ItemStack docked) {
        status = HarvesterStatus.DEVOURING;
        long planet = launcher.getTarget();
        if (level.getGameTime() % 4 == 0) vortex((ServerLevel) level);
        if (!launcher.isSurveyed()) {
            secondsLeft = seconds(launcher.getFlightTicks());
            if (launcher.getSurvey() == null) {
                if (PlanetDimensionManager.isDestroyed(server, planet)) {
                    launcher.surveyed(Map.of()); // another launcher was faster
                } else {
                    launcher.setSurvey(PlanetSurvey.start(server, planet));
                }
            } else if (launcher.getSurvey().isDone()) {
                if (PlanetDimensionManager.isDestroyed(server, planet)) {
                    launcher.surveyed(Map.of());
                } else {
                    launcher.surveyed(launcher.getSurvey().join());
                    PlanetDestroyer.destroy(server, planet);
                }
            }
            return;
        }
        boolean done = launcher.tickFlight();
        int left = launcher.getFlightTicks();
        if (done || left % 20 == 0) {
            launcher.release(20);
            unload(launcher);
        }
        if (done) {
            launcher.finishDevouring();
            HarvesterItem.startCooldown(docked, level.getGameTime());
        }
        status = launcher.getCargo().isEmpty() ? HarvesterStatus.DEVOURING : HarvesterStatus.STORAGE_FULL;
        cargoItems = cargoCount(launcher);
        secondsLeft = seconds(left);
        progress = 1000 - (int) (1000L * left / HarvesterLauncherBlockEntity.DEVOUR_TICKS);
    }

    /** Matter spiralling into the black hole above the launcher. */
    private void vortex(ServerLevel level) {
        BlockPos pos = findLauncher().getBlockPos();
        double turn = level.getGameTime() * 0.15;
        for (int arm = 0; arm < 4; arm++) {
            double angle = turn + arm * Math.PI / 2;
            double x = pos.getX() + 0.5 + Math.cos(angle) * 2.5;
            double z = pos.getZ() + 0.5 + Math.sin(angle) * 2.5;
            // Portal particles fly from the offset towards the point
            level.sendParticles(ParticleTypes.PORTAL, pos.getX() + 0.5, pos.getY() + 4.5, pos.getZ() + 0.5, 0,
                    x - pos.getX() - 0.5, -1.0, z - pos.getZ() - 0.5, 1.0);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, pos.getY() + 4.5, z, 1, 0, 0, 0, 0);
        }
        if (level.getGameTime() % 40 == 0) {
            level.playSound(null, pos, SoundEvents.PORTAL_AMBIENT, SoundSource.BLOCKS, 0.6f, 0.5f);
        }
    }

    private Set<StorageRackBlockEntity> racks() {
        IGrid grid = mainNode.isActive() ? mainNode.getGrid() : null;
        return grid == null ? Set.of() : grid.getMachines(StorageRackBlockEntity.class);
    }

    /** What happens when the harvester arrives: it takes its share of the planet. */
    private void harvest(MinecraftServer server, HarvesterLauncherBlockEntity launcher) {
        long planet = launcher.getTarget();
        if (PlanetDimensionManager.isDestroyed(server, planet)) {
            running = false;
            status = HarvesterStatus.DESTROYED;
            return;
        }
        boolean found;
        if (harvester != null && harvester.area() == HarvesterType.Area.SQUARE) {
            int chunks = Harvesting.findSquare(server, planet);
            found = chunks > 0;
            // Too much for one tick; see collect()
            launcher.setChunksLeft(chunks);
        } else {
            Map<AEItemKey, Long> yield = Harvesting.mineNext(server, planet,
                    harvester != null && harvester.area() == HarvesterType.Area.CHUNK ? 256 : HarvesterType.T1_COLUMNS);
            found = yield != null;
            if (found) {
                yield.forEach((key, amount) -> launcher.getCargo().merge(key, amount, Long::sum));
                minedColumns = PlanetHarvestData.get(server, planet).minedColumns();
            }
        }
        if (!found) {
            running = false;
            status = HarvesterStatus.EXHAUSTED;
        }
    }

    /** Takes in a square over several ticks, each chunk going straight into ME storage. */
    private void collect(MinecraftServer server, HarvesterLauncherBlockEntity launcher) {
        if (!mainNode.isActive()) {
            status = HarvesterStatus.NO_NETWORK;
            return;
        }
        if (PlanetDimensionManager.isDestroyed(server, launcher.getTarget())) {
            launcher.setChunksLeft(0);
            return;
        }
        status = HarvesterStatus.COLLECTING;
        long deadline = System.nanoTime() + COLLECT_NANOS_PER_TICK;
        while (launcher.getChunksLeft() > 0 && launcher.getCargo().isEmpty() && System.nanoTime() < deadline
                && Harvesting.mineSquareChunk(server, launcher.getTarget(), launcher.getChunksLeft(),
                launcher.getComputing(), launcher.getCargo())) {
            launcher.setChunksLeft(launcher.getChunksLeft() - 1);
            if (!launcher.getCargo().isEmpty()) unload(launcher);
        }
        minedColumns = PlanetHarvestData.get(server, launcher.getTarget()).squareSlots() * 256;
        progress = 1000 - 1000 * launcher.getChunksLeft() / SQUARE_CHUNKS;
        cargoItems = cargoCount(launcher);
    }

    private static int cargoCount(HarvesterLauncherBlockEntity launcher) {
        return (int) Math.min(0x3FFFFFFF, launcher.getCargo().values().stream().mapToLong(Long::longValue).sum());
    }

    private static int seconds(int ticks) {
        return Math.min(Short.MAX_VALUE, (ticks + 19) / 20);
    }

    /** Fuel the docked harvester cannot burn, or any fuel while none is docked, belongs in storage. */
    private void storeUnusedFuel() {
        ItemStack fuel = inventory.getStackInSlot(SLOT_FUEL);
        if (fuel.isEmpty()) return;
        AEItemKey key = AEItemKey.of(fuel);
        IGrid grid = mainNode.isActive() ? mainNode.getGrid() : null;
        if (grid == null || harvester != null && harvester.isFuel(key)) return;
        long inserted = StorageHelper.poweredInsert(grid.getEnergyService(), grid.getStorageService().getInventory(),
                key, fuel.getCount(), IActionSource.ofMachine(this));
        if (inserted > 0) inventory.extractItem(SLOT_FUEL, (int) inserted, false);
    }

    private long storedFuel(HarvesterType type) {
        IGrid grid = mainNode.isActive() ? mainNode.getGrid() : null;
        if (grid == null) return 0;
        long stored = 0;
        for (var entry : grid.getStorageService().getCachedInventory()) {
            if (type.isFuel(entry.getKey())) stored += entry.getLongValue();
        }
        return stored;
    }

    /** Fuel for one flight, from the fuel slot first, otherwise from the network. */
    private boolean takeFuel(HarvesterType type, long amount) {
        ItemStack slot = inventory.getStackInSlot(SLOT_FUEL);
        if (!slot.isEmpty() && type.isFuel(AEItemKey.of(slot)) && slot.getCount() >= amount) {
            inventory.extractItem(SLOT_FUEL, (int) amount, false);
            return true;
        }
        IGrid grid = mainNode.isActive() ? mainNode.getGrid() : null;
        if (grid == null) return false;
        MEStorage storage = grid.getStorageService().getInventory();
        IActionSource source = IActionSource.ofMachine(this);
        for (var entry : grid.getStorageService().getCachedInventory()) {
            AEKey key = entry.getKey();
            if (!type.isFuel(key) || storage.extract(key, amount, Actionable.SIMULATE, source) < amount) {
                continue;
            }
            long taken = StorageHelper.poweredExtraction(grid.getEnergyService(), storage, key, amount, source);
            if (taken >= amount) return true;
            // The network ran short of power part way through
            if (taken > 0) storage.insert(key, taken, Actionable.MODULATE, source);
        }
        return false;
    }

    private void unload(HarvesterLauncherBlockEntity launcher) {
        IGrid grid = mainNode.isActive() ? mainNode.getGrid() : null;
        if (grid == null) {
            status = HarvesterStatus.NO_NETWORK;
            return;
        }
        MEStorage storage = grid.getStorageService().getInventory();
        Set<StorageRackBlockEntity> racks = launcher.hasPlanetCargo() ? racks() : Set.of();
        Iterator<Map.Entry<AEItemKey, Long>> it = launcher.getCargo().entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<AEItemKey, Long> entry = it.next();
            long inserted = 0;
            if (launcher.hasPlanetCargo()) {
                // A planet goes straight into the racks: AE2 would want power for every single item
                for (StorageRackBlockEntity rack : racks) {
                    inserted += rack.store(entry.getKey(), entry.getValue() - inserted);
                }
            } else {
                inserted = StorageHelper.poweredInsert(grid.getEnergyService(), storage, entry.getKey(), entry.getValue(),
                        IActionSource.ofMachine(this));
            }
            if (inserted >= entry.getValue()) it.remove();
            else if (inserted > 0) entry.setValue(entry.getValue() - inserted);
        }
        launcher.setChanged();
        // Whatever another harvester brings later goes through the network as usual
        if (launcher.getCargo().isEmpty() && !launcher.isDevouring()) launcher.clearPlanetCargo();
        if (!launcher.getCargo().isEmpty()) status = HarvesterStatus.STORAGE_FULL;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.putBoolean("Running", running);
        tag.putLong("MinedColumns", minedColumns);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        running = tag.getBoolean("Running");
        minedColumns = tag.getLong("MinedColumns");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.planetcraft.launch_interface");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
        return new LaunchInterfaceMenu(containerId, playerInv, this, data);
    }
}
