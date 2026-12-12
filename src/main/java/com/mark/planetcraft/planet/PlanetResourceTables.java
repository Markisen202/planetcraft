package com.mark.planetcraft.planet;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Procedurally rolls per-planet terrain strata (surface, subsurface, deep underground)
 * and dynamically auto-detected ore/resource tables from all installed mods.
 */
public final class PlanetResourceTables {
    private static final List<Block> DEEP_ROCKS = List.of(
            Blocks.STONE,
            Blocks.DEEPSLATE,
            Blocks.BLACKSTONE,
            Blocks.BASALT,
            Blocks.SMOOTH_BASALT,
            Blocks.TUFF,
            Blocks.ANDESITE,
            Blocks.DIORITE,
            Blocks.GRANITE,
            Blocks.CALCITE,
            Blocks.NETHERRACK,
            Blocks.END_STONE,
            Blocks.TERRACOTTA,
            Blocks.RED_TERRACOTTA,
            Blocks.ORANGE_TERRACOTTA,
            Blocks.BROWN_TERRACOTTA,
            Blocks.PRISMARINE,
            Blocks.DARK_PRISMARINE,
            Blocks.DRIPSTONE_BLOCK,
            Blocks.PACKED_MUD,
            Blocks.SANDSTONE,
            Blocks.RED_SANDSTONE,
            Blocks.SOUL_SOIL
    );

    private static final List<Block> SUBSURFACE_ROCKS = List.of(
            Blocks.STONE,
            Blocks.COBBLESTONE,
            Blocks.MOSSY_COBBLESTONE,
            Blocks.DEEPSLATE,
            Blocks.COBBLED_DEEPSLATE,
            Blocks.BLACKSTONE,
            Blocks.BASALT,
            Blocks.TUFF,
            Blocks.ANDESITE,
            Blocks.DIORITE,
            Blocks.GRANITE,
            Blocks.CALCITE,
            Blocks.NETHERRACK,
            Blocks.END_STONE,
            Blocks.TERRACOTTA,
            Blocks.RED_TERRACOTTA,
            Blocks.SMOOTH_SANDSTONE,
            Blocks.RED_SANDSTONE,
            Blocks.DRIPSTONE_BLOCK,
            Blocks.PACKED_MUD,
            Blocks.CLAY,
            Blocks.GRAVEL,
            Blocks.SOUL_SAND,
            Blocks.SOUL_SOIL,
            Blocks.BLUE_ICE,
            Blocks.PACKED_ICE,
            Blocks.MOSS_BLOCK
    );

    private static final List<Block> SURFACE_BLOCKS = List.of(
            Blocks.GRASS_BLOCK,
            Blocks.MOSS_BLOCK,
            Blocks.MYCELIUM,
            Blocks.PODZOL,
            Blocks.COARSE_DIRT,
            Blocks.SAND,
            Blocks.RED_SAND,
            Blocks.GRAVEL,
            Blocks.SANDSTONE,
            Blocks.RED_SANDSTONE,
            Blocks.TERRACOTTA,
            Blocks.PACKED_ICE,
            Blocks.BLUE_ICE,
            Blocks.SNOW_BLOCK,
            Blocks.BASALT,
            Blocks.BLACKSTONE,
            Blocks.NETHERRACK,
            Blocks.CRIMSON_NYLIUM,
            Blocks.WARPED_NYLIUM,
            Blocks.SOUL_SAND,
            Blocks.SOUL_SOIL,
            Blocks.END_STONE,
            Blocks.TUFF,
            Blocks.CALCITE,
            Blocks.ANDESITE,
            Blocks.DRIPSTONE_BLOCK,
            Blocks.OBSIDIAN
    );

    private static final List<Block> NATURAL_RESOURCES = List.of(
            Blocks.RAW_IRON_BLOCK,
            Blocks.RAW_COPPER_BLOCK,
            Blocks.RAW_GOLD_BLOCK,
            Blocks.GILDED_BLACKSTONE,
            Blocks.GLOWSTONE,
            Blocks.MAGMA_BLOCK,
            Blocks.SOUL_SAND,
            Blocks.SOUL_SOIL,
            Blocks.SHROOMLIGHT,
            Blocks.NETHER_WART_BLOCK,
            Blocks.WARPED_WART_BLOCK,
            Blocks.END_STONE,
            Blocks.AMETHYST_BLOCK,
            Blocks.BUDDING_AMETHYST,
            Blocks.OBSIDIAN,
            Blocks.CRYING_OBSIDIAN,
            Blocks.CALCITE,
            Blocks.DRIPSTONE_BLOCK,
            Blocks.PACKED_ICE,
            Blocks.BLUE_ICE,
            Blocks.CLAY,
            Blocks.PRISMARINE
    );

    private PlanetResourceTables() {
    }

    public static Block rollDeepBlock(Random rng, PlanetArchetype archetype) {
        if (rng.nextDouble() < 0.20) {
            return archetype.deepBlock();
        }
        return DEEP_ROCKS.get(rng.nextInt(DEEP_ROCKS.size()));
    }

    public static Block rollSubsurfaceBlock(Random rng, PlanetArchetype archetype) {
        if (rng.nextDouble() < 0.20) {
            return archetype.subsurfaceBlock();
        }
        return SUBSURFACE_ROCKS.get(rng.nextInt(SUBSURFACE_ROCKS.size()));
    }

    public static Block rollSurfaceBlock(Random rng, PlanetArchetype archetype) {
        if (rng.nextDouble() < 0.25) {
            return archetype.surfaceBlock();
        }
        return SURFACE_BLOCKS.get(rng.nextInt(SURFACE_BLOCKS.size()));
    }

    private static boolean isRareOre(ResourceLocation id) {
        String ns = id.getNamespace();
        String path = id.getPath();
        return ns.equals("allthemodium") || path.equals("ancient_debris");
    }

    /**
     * Dynamically collects all ore blocks registered across vanilla and all installed mods
     * using NeoForge's c:ores tag (with registry-name fallback), sorted deterministically.
     */
    private static void collectAllOres(List<Block> normalOres, List<Block> rareOres) {
        List<ResourceLocation> ids = new ArrayList<>();
        for (var entry : BuiltInRegistries.BLOCK.entrySet()) {
            ResourceLocation id = entry.getKey().location();
            Block block = entry.getValue();
            if (block == Blocks.AIR) continue;
            boolean isOre = block.defaultBlockState().is(Tags.Blocks.ORES)
                    || id.getPath().endsWith("_ore")
                    || id.getPath().equals("ancient_debris");
            if (isOre) {
                ids.add(id);
            }
        }
        // Sort deterministically by registry ID so client and server always shuffle identically
        ids.sort(Comparator.comparing(ResourceLocation::toString));

        for (ResourceLocation id : ids) {
            Block block = BuiltInRegistries.BLOCK.get(id);
            if (isRareOre(id)) {
                rareOres.add(block);
            } else {
                normalOres.add(block);
            }
        }
    }

    public static List<Block> rollResourceTable(Random rng) {
        List<Block> orePool = new ArrayList<>();
        List<Block> rarePool = new ArrayList<>();
        collectAllOres(orePool, rarePool);

        Collections.shuffle(orePool, rng);
        List<Block> naturalPool = new ArrayList<>(NATURAL_RESOURCES);
        Collections.shuffle(naturalPool, rng);

        Set<Block> chosen = new LinkedHashSet<>();
        int totalTarget = 8 + rng.nextInt(9); // 8 to 16 resources per planet
        int naturalCount = 1 + rng.nextInt(3); // 1 to 3 natural blocks
        int oreCount = totalTarget - naturalCount;

        for (int i = 0; i < oreCount && i < orePool.size(); i++) {
            chosen.add(orePool.get(i));
        }
        for (int i = 0; i < naturalCount && i < naturalPool.size(); i++) {
            chosen.add(naturalPool.get(i));
        }

        // 25% chance to include a rare endgame ore (Ancient Debris / Allthemodium / Vibranium / Unobtainium)
        if (!rarePool.isEmpty() && rng.nextDouble() < 0.25) {
            chosen.add(rarePool.get(rng.nextInt(rarePool.size())));
        }

        return List.copyOf(chosen);
    }
}
