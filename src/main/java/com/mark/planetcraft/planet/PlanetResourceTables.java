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
 * Builds per-planet resource tables from the archetype's themed resources plus
 * auto-detected ores from all installed mods.
 */
public final class PlanetResourceTables {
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

    private static final List<String> ALLTHEMODIUM_ORES = List.of(
            "allthemodium:allthemodium_ore", "allthemodium:vibranium_ore", "allthemodium:unobtainium_ore");

    private PlanetResourceTables() {
    }

    public static boolean isAllthemodium(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("allthemodium");
    }

    public static boolean isRareOre(Block block) {
        return isRareOre(BuiltInRegistries.BLOCK.getKey(block));
    }

    private static boolean isRareOre(ResourceLocation id) {
        String ns = id.getNamespace();
        String path = id.getPath();
        return ns.equals("allthemodium") || path.equals("ancient_debris");
    }

    /**
     * Collects all common ore blocks registered across vanilla and all installed mods
     * (c:ores tag with registry-name fallback), sorted deterministically. Rare ores are
     * left out: they only appear where an archetype lists them.
     */
    private static List<Block> collectCommonOres() {
        List<ResourceLocation> ids = new ArrayList<>();
        for (var entry : BuiltInRegistries.BLOCK.entrySet()) {
            ResourceLocation id = entry.getKey().location();
            Block block = entry.getValue();
            if (block == Blocks.AIR || isRareOre(id)) continue;
            if (block.defaultBlockState().is(Tags.Blocks.ORES) || id.getPath().endsWith("_ore")) {
                ids.add(id);
            }
        }
        // Sort deterministically by registry ID so client and server always shuffle identically
        ids.sort(Comparator.comparing(ResourceLocation::toString));

        List<Block> ores = new ArrayList<>(ids.size());
        for (ResourceLocation id : ids) {
            ores.add(BuiltInRegistries.BLOCK.get(id));
        }
        return ores;
    }

    /**
     * The archetype's themed resources (those whose mod is installed), plus a few random
     * common ores and natural blocks so two planets of one type still differ.
     */
    public static List<Block> rollResourceTable(Random rng, PlanetArchetype archetype, int tier) {
        Set<Block> chosen = new LinkedHashSet<>();
        for (String id : archetype.resourceIds()) {
            BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).ifPresent(chosen::add);
        }

        List<Block> orePool = collectCommonOres();
        orePool.removeAll(chosen);
        Collections.shuffle(orePool, rng);
        List<Block> naturalPool = new ArrayList<>(NATURAL_RESOURCES);
        naturalPool.removeAll(chosen);
        Collections.shuffle(naturalPool, rng);

        int extraOres = 1 + rng.nextInt(2); // 1 to 2 random common ores
        chosen.addAll(orePool.subList(0, Math.min(extraOres, orePool.size())));
        chosen.add(naturalPool.get(0));

        // Allthemodium-family ores exist only on T3 and T4 planets
        if (tier >= 3) {
            for (String id : ALLTHEMODIUM_ORES) {
                BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).ifPresent(chosen::add);
            }
        }

        return List.copyOf(chosen);
    }
}
