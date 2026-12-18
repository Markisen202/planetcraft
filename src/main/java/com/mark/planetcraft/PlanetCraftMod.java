package com.mark.planetcraft;

import appeng.api.AECapabilities;
import com.mark.planetcraft.block.HarvesterLauncherBlock;
import com.mark.planetcraft.block.HarvesterLauncherBlockEntity;
import com.mark.planetcraft.block.LaunchInterfaceBlockEntity;
import com.mark.planetcraft.block.MachineBlock;
import com.mark.planetcraft.block.StorageRackBlock;
import com.mark.planetcraft.block.StorageRackBlockEntity;
import com.mark.planetcraft.client.HarvesterLauncherRenderer;
import com.mark.planetcraft.client.SingularitySky;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import com.mark.planetcraft.client.LaunchInterfaceScreen;
import com.mark.planetcraft.client.StorageRackScreen;
import com.mark.planetcraft.menu.LaunchInterfaceMenu;
import com.mark.planetcraft.menu.StorageRackMenu;
import com.mark.planetcraft.block.LaunchPadBlock;
import com.mark.planetcraft.block.LaunchPadBlockEntity;
import com.mark.planetcraft.block.UniversalWarpPadBlock;
import com.mark.planetcraft.block.UniversalWarpPadBlockEntity;
import com.mark.planetcraft.block.WarpPadBlock;
import com.mark.planetcraft.block.WarpPadBlockEntity;
import com.mark.planetcraft.client.LaunchPadScreen;
import com.mark.planetcraft.client.UniversalWarpScreen;
import com.mark.planetcraft.harvest.HarvesterType;
import com.mark.planetcraft.item.HarvesterItem;
import com.mark.planetcraft.item.PlanetDataCardItem;
import com.mark.planetcraft.item.ProbeSondeItem;
import com.mark.planetcraft.item.SatelliteItem;
import com.mark.planetcraft.item.SpaceSuitItem;
import com.mark.planetcraft.item.SuitUpgradeItem;
import com.mark.planetcraft.menu.LaunchPadMenu;
import com.mark.planetcraft.menu.UniversalWarpMenu;
import com.mark.planetcraft.network.BindPlanetCardPayload;
import com.mark.planetcraft.network.LaunchScanPayload;
import com.mark.planetcraft.network.SyncPlanetDimensionPayload;
import com.mark.planetcraft.network.SyncScannedPlanetsPayload;
import com.mark.planetcraft.network.UniversalWarpPayload;
import com.mark.planetcraft.planet.PlanetChunkGenerator;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

import java.util.EnumMap;
import java.util.List;

@Mod(PlanetCraftMod.MODID)
public class PlanetCraftMod {
    public static final String MODID = "planetcraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredHolder<MapCodec<? extends ChunkGenerator>, MapCodec<PlanetChunkGenerator>> PLANET_CHUNK_GENERATOR =
            CHUNK_GENERATORS.register("planet_chunk_generator", () -> PlanetChunkGenerator.CODEC);

    // Blocks
    public static final DeferredBlock<LaunchPadBlock> LAUNCH_PAD = BLOCKS.register("launch_pad",
            () -> new LaunchPadBlock(BlockBehaviour.Properties.of().strength(4.0f, 12.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<WarpPadBlock> WARP_PAD = BLOCKS.register("warp_pad",
            () -> new WarpPadBlock(BlockBehaviour.Properties.of().strength(4.0f, 12.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredBlock<UniversalWarpPadBlock> UNIVERSAL_WARP_PAD = BLOCKS.register("universal_warp_pad",
            () -> new UniversalWarpPadBlock(BlockBehaviour.Properties.of().strength(6.0f, 24.0f).sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops().noOcclusion()));

    public static final DeferredBlock<Block> HARVESTER_T1 = BLOCKS.register("planetary_harvester_t1",
            () -> new Block(machine().noOcclusion()));
    public static final DeferredBlock<Block> HARVESTER_T2 = BLOCKS.register("planetary_harvester_t2",
            () -> new Block(machine().noOcclusion()));
    public static final DeferredBlock<Block> HARVESTER_T3 = BLOCKS.register("planetary_harvester_t3",
            () -> new Block(machine().noOcclusion()));
    public static final DeferredBlock<Block> HARVESTER_T4 = BLOCKS.register("planetary_harvester_t4",
            () -> new Block(machine().noOcclusion()));
    public static final DeferredBlock<HarvesterLauncherBlock> HARVESTER_LAUNCHER = BLOCKS.register("harvester_launcher",
            () -> new HarvesterLauncherBlock(machine().noOcclusion()));
    public static final DeferredBlock<MachineBlock<LaunchInterfaceBlockEntity>> LAUNCH_INTERFACE = BLOCKS.register("launch_interface",
            () -> new MachineBlock<>(machine(), LaunchInterfaceBlockEntity::new, () -> PlanetCraftMod.LAUNCH_INTERFACE_BE.get(),
                    LaunchInterfaceBlockEntity::serverTick, LaunchInterfaceBlockEntity::getInventory));
    // No tool needed: a rack broken by hand must not lose its contents
    public static final DeferredBlock<StorageRackBlock> STORAGE_RACK = BLOCKS.register("planetary_storage_rack",
            () -> new StorageRackBlock(BlockBehaviour.Properties.of().strength(4.0f, 12.0f).sound(SoundType.METAL)));

    public static final DeferredItem<HarvesterItem> HARVESTER_T1_ITEM = ITEMS.register("planetary_harvester_t1",
            () -> new HarvesterItem(HARVESTER_T1.get(), HarvesterType.T1, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<HarvesterItem> HARVESTER_T2_ITEM = ITEMS.register("planetary_harvester_t2",
            () -> new HarvesterItem(HARVESTER_T2.get(), HarvesterType.T2, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<HarvesterItem> HARVESTER_T3_ITEM = ITEMS.register("planetary_harvester_t3",
            () -> new HarvesterItem(HARVESTER_T3.get(), HarvesterType.T3, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<HarvesterItem> HARVESTER_T4_ITEM = ITEMS.register("planetary_harvester_t4",
            () -> new HarvesterItem(HARVESTER_T4.get(), HarvesterType.T4,
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<BlockItem> HARVESTER_LAUNCHER_ITEM = ITEMS.registerSimpleBlockItem(HARVESTER_LAUNCHER);
    public static final DeferredItem<BlockItem> LAUNCH_INTERFACE_ITEM = ITEMS.registerSimpleBlockItem(LAUNCH_INTERFACE);
    public static final DeferredItem<BlockItem> STORAGE_RACK_ITEM = ITEMS.registerSimpleBlockItem(STORAGE_RACK,
            new Item.Properties().fireResistant());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HarvesterLauncherBlockEntity>> HARVESTER_LAUNCHER_BE =
            BLOCK_ENTITIES.register("harvester_launcher", () -> BlockEntityType.Builder.of(HarvesterLauncherBlockEntity::new, HARVESTER_LAUNCHER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaunchInterfaceBlockEntity>> LAUNCH_INTERFACE_BE =
            BLOCK_ENTITIES.register("launch_interface", () -> BlockEntityType.Builder.of(LaunchInterfaceBlockEntity::new, LAUNCH_INTERFACE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StorageRackBlockEntity>> STORAGE_RACK_BE =
            BLOCK_ENTITIES.register("planetary_storage_rack", () -> BlockEntityType.Builder.of(StorageRackBlockEntity::new, STORAGE_RACK.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<LaunchInterfaceMenu>> LAUNCH_INTERFACE_MENU =
            MENUS.register("launch_interface", () -> IMenuTypeExtension.create(LaunchInterfaceMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<StorageRackMenu>> STORAGE_RACK_MENU =
            MENUS.register("planetary_storage_rack", () -> IMenuTypeExtension.create(StorageRackMenu::new));

    private static BlockBehaviour.Properties machine() {
        return BlockBehaviour.Properties.of().strength(4.0f, 12.0f).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    // Block Items
    public static final DeferredItem<BlockItem> LAUNCH_PAD_ITEM = ITEMS.registerSimpleBlockItem(LAUNCH_PAD);
    public static final DeferredItem<BlockItem> WARP_PAD_ITEM = ITEMS.registerSimpleBlockItem(WARP_PAD);
    public static final DeferredItem<BlockItem> UNIVERSAL_WARP_PAD_ITEM = ITEMS.registerSimpleBlockItem(UNIVERSAL_WARP_PAD);

    // Block Entities
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaunchPadBlockEntity>> LAUNCH_PAD_BE =
            BLOCK_ENTITIES.register("launch_pad", () -> BlockEntityType.Builder.of(LaunchPadBlockEntity::new, LAUNCH_PAD.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WarpPadBlockEntity>> WARP_PAD_BE =
            BLOCK_ENTITIES.register("warp_pad", () -> BlockEntityType.Builder.of(WarpPadBlockEntity::new, WARP_PAD.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<UniversalWarpPadBlockEntity>> UNIVERSAL_WARP_PAD_BE =
            BLOCK_ENTITIES.register("universal_warp_pad", () -> BlockEntityType.Builder.of(UniversalWarpPadBlockEntity::new, UNIVERSAL_WARP_PAD.get()).build(null));

    // Menus
    public static final DeferredHolder<MenuType<?>, MenuType<LaunchPadMenu>> LAUNCH_PAD_MENU =
            MENUS.register("launch_pad", () -> IMenuTypeExtension.create(LaunchPadMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<UniversalWarpMenu>> UNIVERSAL_WARP_MENU =
            MENUS.register("universal_warp_pad", () -> IMenuTypeExtension.create(UniversalWarpMenu::new));

    // Armor Material
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SPACE_SUIT_MATERIAL =
            ARMOR_MATERIALS.register("space_suit", () -> new ArmorMaterial(
                    Util.make(new EnumMap<>(ArmorItem.Type.class), map -> {
                        map.put(ArmorItem.Type.BOOTS, 2);
                        map.put(ArmorItem.Type.LEGGINGS, 5);
                        map.put(ArmorItem.Type.CHESTPLATE, 6);
                        map.put(ArmorItem.Type.HELMET, 2);
                        map.put(ArmorItem.Type.BODY, 5);
                    }),
                    12,
                    SoundEvents.ARMOR_EQUIP_IRON,
                    () -> Ingredient.EMPTY,
                    List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(MODID, "space_suit"))),
                    1.0f,
                    0.0f
            ));

    // Satellites & Probes
    public static final DeferredItem<SatelliteItem> SATELLITE_T1 = ITEMS.register("scanner_satellite_t1", () -> new SatelliteItem(1, new Item.Properties()));
    public static final DeferredItem<SatelliteItem> SATELLITE_T2 = ITEMS.register("scanner_satellite_t2", () -> new SatelliteItem(2, new Item.Properties()));
    public static final DeferredItem<SatelliteItem> SATELLITE_T3 = ITEMS.register("scanner_satellite_t3", () -> new SatelliteItem(3, new Item.Properties()));
    public static final DeferredItem<SatelliteItem> SATELLITE_T4 = ITEMS.register("scanner_satellite_t4", () -> new SatelliteItem(4, new Item.Properties()));

    public static final DeferredItem<ProbeSondeItem> PROBE_T1 = ITEMS.register("probe_sonde_t1", () -> new ProbeSondeItem(1, new Item.Properties()));
    public static final DeferredItem<ProbeSondeItem> PROBE_T2 = ITEMS.register("probe_sonde_t2", () -> new ProbeSondeItem(2, new Item.Properties()));
    public static final DeferredItem<ProbeSondeItem> PROBE_T3 = ITEMS.register("probe_sonde_t3", () -> new ProbeSondeItem(3, new Item.Properties()));
    public static final DeferredItem<ProbeSondeItem> PROBE_T4 = ITEMS.register("probe_sonde_t4", () -> new ProbeSondeItem(4, new Item.Properties()));

    public static final DeferredItem<PlanetDataCardItem> PLANET_DATA_CARD = ITEMS.register("planet_data_card", () -> new PlanetDataCardItem(new Item.Properties()));

    // Space Suit & Upgrades
    public static final DeferredItem<SpaceSuitItem> SPACE_HELMET = ITEMS.register("space_helmet", () -> new SpaceSuitItem(SPACE_SUIT_MATERIAL, ArmorItem.Type.HELMET, new Item.Properties().durability(320)));
    public static final DeferredItem<SpaceSuitItem> SPACE_CHESTPLATE = ITEMS.register("space_chestplate", () -> new SpaceSuitItem(SPACE_SUIT_MATERIAL, ArmorItem.Type.CHESTPLATE, new Item.Properties().durability(420)));
    public static final DeferredItem<SpaceSuitItem> SPACE_LEGGINGS = ITEMS.register("space_leggings", () -> new SpaceSuitItem(SPACE_SUIT_MATERIAL, ArmorItem.Type.LEGGINGS, new Item.Properties().durability(390)));
    public static final DeferredItem<SpaceSuitItem> SPACE_BOOTS = ITEMS.register("space_boots", () -> new SpaceSuitItem(SPACE_SUIT_MATERIAL, ArmorItem.Type.BOOTS, new Item.Properties().durability(340)));

    public static final DeferredItem<SuitUpgradeItem> OXYGEN_UPGRADE = ITEMS.register("oxygen_upgrade", () -> new SuitUpgradeItem(SpaceSuitItem.TAG_OXYGEN, "Oxygen Module", new Item.Properties()));
    public static final DeferredItem<SuitUpgradeItem> THERMAL_UPGRADE = ITEMS.register("thermal_upgrade", () -> new SuitUpgradeItem(SpaceSuitItem.TAG_THERMAL, "Thermal Regulator", new Item.Properties()));
    public static final DeferredItem<SuitUpgradeItem> GRAVITY_UPGRADE_T1 = ITEMS.register("gravity_upgrade_t1", () -> new SuitUpgradeItem(SpaceSuitItem.TAG_GRAVITY_T1, "Gravitational Stabilizer (T1)", new Item.Properties()));
    public static final DeferredItem<SuitUpgradeItem> GRAVITY_UPGRADE_T2 = ITEMS.register("gravity_upgrade_t2", () -> new SuitUpgradeItem(SpaceSuitItem.TAG_GRAVITY_T2, "Gravitational Stabilizer (T2)", new Item.Properties()));
    public static final DeferredItem<SuitUpgradeItem> RADIATION_UPGRADE = ITEMS.register("radiation_upgrade", () -> new SuitUpgradeItem(SpaceSuitItem.TAG_RADIATION, "Radiation Shielding Module", new Item.Properties()));

    public static final DeferredItem<Item> BLACK_HOLE = ITEMS.register("black_hole",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> PLANET_TAB =
            CREATIVE_TABS.register("planetcraft_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.planetcraft"))
                    .icon(() -> SATELLITE_T1.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(LAUNCH_PAD_ITEM.get());
                        output.accept(WARP_PAD_ITEM.get());
                        output.accept(UNIVERSAL_WARP_PAD_ITEM.get());
                        output.accept(HARVESTER_T1_ITEM.get());
                        output.accept(HARVESTER_T2_ITEM.get());
                        output.accept(HARVESTER_T3_ITEM.get());
                        output.accept(HARVESTER_T4_ITEM.get());
                        output.accept(HARVESTER_LAUNCHER_ITEM.get());
                        output.accept(LAUNCH_INTERFACE_ITEM.get());
                        output.accept(STORAGE_RACK_ITEM.get());
                        output.accept(PLANET_DATA_CARD.get());
                        output.accept(SATELLITE_T1.get());
                        output.accept(SATELLITE_T2.get());
                        output.accept(SATELLITE_T3.get());
                        output.accept(SATELLITE_T4.get());
                        output.accept(PROBE_T1.get());
                        output.accept(PROBE_T2.get());
                        output.accept(PROBE_T3.get());
                        output.accept(PROBE_T4.get());
                        output.accept(SPACE_HELMET.get());
                        output.accept(SPACE_CHESTPLATE.get());
                        output.accept(SPACE_LEGGINGS.get());
                        output.accept(SPACE_BOOTS.get());
                        output.accept(OXYGEN_UPGRADE.get());
                        output.accept(THERMAL_UPGRADE.get());
                        output.accept(GRAVITY_UPGRADE_T1.get());
                        output.accept(GRAVITY_UPGRADE_T2.get());
                        output.accept(RADIATION_UPGRADE.get());
                        output.accept(BLACK_HOLE.get());
                    })
                    .build());

    public PlanetCraftMod(IEventBus modEventBus, ModContainer modContainer) {
        CHUNK_GENERATORS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        ARMOR_MATERIALS.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);

        modEventBus.addListener(this::registerPayloads);
        modEventBus.addListener(this::registerCapabilities);
        LOGGER.info("PlanetCraft initialized!");
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(SyncPlanetDimensionPayload.TYPE, SyncPlanetDimensionPayload.STREAM_CODEC, SyncPlanetDimensionPayload::handleClient);
        registrar.playToClient(SyncScannedPlanetsPayload.TYPE, SyncScannedPlanetsPayload.STREAM_CODEC, SyncScannedPlanetsPayload::handleClient);
        registrar.playToServer(LaunchScanPayload.TYPE, LaunchScanPayload.STREAM_CODEC, LaunchScanPayload::handleServer);
        registrar.playToServer(BindPlanetCardPayload.TYPE, BindPlanetCardPayload.STREAM_CODEC, BindPlanetCardPayload::handleServer);
        registrar.playToServer(UniversalWarpPayload.TYPE, UniversalWarpPayload.STREAM_CODEC, UniversalWarpPayload::handleServer);
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, LAUNCH_PAD_BE.get(), (be, side) -> be.getEnergyStorage());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, WARP_PAD_BE.get(), (be, side) -> be.getEnergyStorage());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, UNIVERSAL_WARP_PAD_BE.get(), (be, side) -> be.getEnergyStorage());

        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, LAUNCH_INTERFACE_BE.get(), (be, context) -> be);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, STORAGE_RACK_BE.get(), (be, context) -> be);

        event.registerItem(mekanism.common.capabilities.Capabilities.RADIATION_SHIELDING,
                (stack, ctx) -> () -> SpaceSuitItem.radiationShielding(stack), SPACE_CHESTPLATE.get());

        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, ctx) -> ((SatelliteItem) stack.getItem()).createEnergyStorage(stack),
                SATELLITE_T1.get(), SATELLITE_T2.get(), SATELLITE_T3.get(), SATELLITE_T4.get());
    }

    @EventBusSubscriber(modid = MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(LAUNCH_PAD_MENU.get(), LaunchPadScreen::new);
            event.register(UNIVERSAL_WARP_MENU.get(), UniversalWarpScreen::new);
            event.register(LAUNCH_INTERFACE_MENU.get(), LaunchInterfaceScreen::new);
            event.register(STORAGE_RACK_MENU.get(), StorageRackScreen::new);
        }

        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(HARVESTER_LAUNCHER_BE.get(), HarvesterLauncherRenderer::new);
        }

        @SubscribeEvent
        public static void registerDimensionEffects(RegisterDimensionSpecialEffectsEvent event) {
            event.register(SingularitySky.ID, new SingularitySky());
        }
    }
}
