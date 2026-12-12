package com.mark.planetcraft.planet;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.DimensionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Distinct non-Overworld planetary archetypes across Tiers 1-4 with terrain blocks,
 * fluids, atmosphere, temperature range, radiation hazard, and ore pools.
 */
public enum PlanetArchetype {
    // --- Tier 1: < 16k x 16k (Low Gravity, No Fall Damage) ---
    METALLIC_CRATER(
            "Cratered Moon",
            1, 10, false,
            "planet_cold",
            Biomes.STONY_PEAKS,
            Blocks.TUFF,
            Blocks.ANDESITE,
            Blocks.DEEPSLATE,
            Blocks.AIR,
            0.85f,
            "Trace Vacuum (No Air)",
            false,
            -65,
            List.of(Blocks.DEEPSLATE_IRON_ORE, Blocks.DEEPSLATE_COPPER_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.RAW_IRON_BLOCK, Blocks.RAW_COPPER_BLOCK)
    ),
    SHATTERED_ASTEROID(
            "Shattered Asteroid",
            1, 10, false,
            "planet_cold",
            Biomes.END_BARRENS,
            Blocks.ANDESITE,
            Blocks.COBBLESTONE,
            Blocks.DEEPSLATE,
            Blocks.AIR,
            0.95f,
            "Hard Vacuum (No Air)",
            false,
            -120,
            List.of(Blocks.GOLD_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.COPPER_ORE, Blocks.RAW_GOLD_BLOCK, Blocks.RAW_IRON_BLOCK)
    ),
    CRYSTAL_TUNDRA(
            "Frozen Dwarf Moon",
            1, 10, false,
            "planet_cold",
            Biomes.ICE_SPIKES,
            Blocks.PACKED_ICE,
            Blocks.BLUE_ICE,
            Blocks.DEEPSLATE,
            Blocks.WATER,
            0.25f,
            "Nitrogen / Argon (Unbreathable)",
            false,
            -110,
            List.of(Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_LAPIS_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.AMETHYST_BLOCK, Blocks.BLUE_ICE)
    ),
    RED_RUST_WASTES(
            "Rust Wastes",
            1, 8, false,
            "planet_normal",
            Biomes.BADLANDS,
            Blocks.RED_SANDSTONE,
            Blocks.RED_TERRACOTTA,
            Blocks.DEEPSLATE,
            Blocks.AIR,
            0.60f,
            "Thin CO2 (Unbreathable)",
            false,
            -25,
            List.of(Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.GOLD_ORE, Blocks.REDSTONE_ORE, Blocks.RAW_IRON_BLOCK)
    ),

    // --- Tier 2: 64k x 64k (Normal Gravity, Fall Damage) ---
    AMETHYST_CAVERN(
            "Crystal World",
            2, 10, false,
            "planet_normal",
            Biomes.LUSH_CAVES,
            Blocks.CALCITE,
            Blocks.TUFF,
            Blocks.DEEPSLATE,
            Blocks.WATER,
            0.30f,
            "Nitrogen / Oxygen (Breathable)",
            true,
            18,
            List.of(Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.DEEPSLATE_LAPIS_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_EMERALD_ORE)
    ),
    SULFUR_DESERT(
            "Scorched Desert",
            2, 10, false,
            "planet_hot",
            Biomes.DESERT,
            Blocks.END_STONE,
            Blocks.SMOOTH_SANDSTONE,
            Blocks.TERRACOTTA,
            Blocks.AIR,
            0.30f,
            "Sulfur Vapor / Nitrogen",
            false,
            72,
            List.of(Blocks.COPPER_ORE, Blocks.GOLD_ORE, Blocks.REDSTONE_ORE, Blocks.RAW_COPPER_BLOCK, Blocks.GLOWSTONE)
    ),
    TOXIC_FUNGAL(
            "Lush Exoplanet",
            2, 10, false,
            "planet_normal",
            Biomes.WARPED_FOREST,
            Blocks.MYCELIUM,
            Blocks.MOSS_BLOCK,
            Blocks.DEEPSLATE,
            Blocks.WATER,
            0.20f,
            "Oxygen / Methane (Breathable)",
            true,
            24,
            List.of(Blocks.DEEPSLATE_EMERALD_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.COAL_ORE, Blocks.WARPED_WART_BLOCK, Blocks.SHROOMLIGHT)
    ),

    // --- Tier 3: 128k x 128k (Heavy Gravity: Slowness + Hunger, Stabilizer T1+) ---
    SCORCHED_BASALT(
            "Volcanic Magma World",
            3, 10, false,
            "planet_hot",
            Biomes.BASALT_DELTAS,
            Blocks.BASALT,
            Blocks.BLACKSTONE,
            Blocks.DEEPSLATE,
            Blocks.LAVA,
            0.35f,
            "CO2 / Sulfur Dioxide (Toxic)",
            false,
            165,
            List.of(Blocks.NETHER_GOLD_ORE, Blocks.NETHER_QUARTZ_ORE, Blocks.DEEPSLATE_COAL_ORE, Blocks.ANCIENT_DEBRIS, Blocks.MAGMA_BLOCK, Blocks.GILDED_BLACKSTONE)
    ),
    CRIMSON_CALDERA(
            "Crimson Caldera",
            3, 8, false,
            "planet_hot",
            Biomes.CRIMSON_FOREST,
            Blocks.NETHERRACK,
            Blocks.NETHER_BRICKS,
            Blocks.BLACKSTONE,
            Blocks.LAVA,
            0.45f,
            "Sulfur / Ash Vapor (Toxic)",
            false,
            210,
            List.of(Blocks.NETHER_GOLD_ORE, Blocks.NETHER_QUARTZ_ORE, Blocks.ANCIENT_DEBRIS, Blocks.GILDED_BLACKSTONE, Blocks.GLOWSTONE, Blocks.SHROOMLIGHT)
    ),
    IRRADIATED_WASTELAND(
            "Irradiated Wasteland",
            3, 10, true,
            "planet_normal",
            Biomes.SWAMP,
            Blocks.MUD,
            Blocks.COARSE_DIRT,
            Blocks.DEEPSLATE,
            Blocks.WATER,
            0.45f,
            "Radon / Chlorine (Irradiated)",
            false,
            32,
            List.of(Blocks.DEEPSLATE_GOLD_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.DEEPSLATE_EMERALD_ORE, Blocks.RAW_GOLD_BLOCK)
    ),
    SUB_GLACIAL_OCEAN(
            "Sub-Glacial Ocean",
            3, 10, false,
            "planet_cold",
            Biomes.DEEP_FROZEN_OCEAN,
            Blocks.BLUE_ICE,
            Blocks.PACKED_ICE,
            Blocks.PRISMARINE,
            Blocks.WATER,
            0.20f,
            "Dense Nitrogen (Unbreathable)",
            false,
            -85,
            List.of(Blocks.PRISMARINE, Blocks.SEA_LANTERN, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_LAPIS_ORE)
    ),

    // --- Tier 4: 256k x 256k (Crushing Gravity: Rapid Damage, Stabilizer T2) ---
    OBSIDIAN_SHATTER(
            "Obsidian Super-Core",
            4, 10, false,
            "planet_hot",
            Biomes.SOUL_SAND_VALLEY,
            Blocks.OBSIDIAN,
            Blocks.CRYING_OBSIDIAN,
            Blocks.BLACKSTONE,
            Blocks.LAVA,
            0.55f,
            "Superheated Carbon Monoxide",
            false,
            195,
            List.of(Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.CRYING_OBSIDIAN, Blocks.NETHER_QUARTZ_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.SOUL_SAND)
    ),
    FALLOUT_REMNANT(
            "Fallout Remnant",
            4, 10, true,
            "planet_normal",
            Biomes.BASALT_DELTAS,
            Blocks.BLACKSTONE,
            Blocks.TUFF,
            Blocks.OBSIDIAN,
            Blocks.AIR,
            0.65f,
            "Ionized Fallout (Irradiated)",
            false,
            45,
            List.of(Blocks.ANCIENT_DEBRIS, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.GLOWSTONE)
    ),
    VOID_EXPANSE(
            "Singularity Frontier",
            4, 3, true,
            "planet_cold",
            Biomes.END_HIGHLANDS,
            Blocks.OBSIDIAN,
            Blocks.CRYING_OBSIDIAN,
            Blocks.END_STONE,
            Blocks.AIR,
            0.40f,
            "Ambient Void Radiation (No Air)",
            false,
            -140,
            List.of(Blocks.PURPUR_BLOCK, Blocks.CRYING_OBSIDIAN, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_EMERALD_ORE, Blocks.AMETHYST_BLOCK, Blocks.ANCIENT_DEBRIS)
    );

    private final String displayName;
    private final int tier;
    private final int spawnWeight;
    private final boolean irradiated;
    private final ResourceKey<DimensionType> dimensionTypeKey;
    private final ResourceKey<Biome> biomeKey;
    private final Block surfaceBlock;
    private final Block subsurfaceBlock;
    private final Block deepBlock;
    private final Block fluidBlock;
    private final float craterStrength;
    private final String gasComposition;
    private final boolean breathable;
    private final int baseTemperatureC;
    private final List<Block> primaryOres;

    PlanetArchetype(
            String displayName,
            int tier,
            int spawnWeight,
            boolean irradiated,
            String dimTypePath,
            ResourceKey<Biome> biomeKey,
            Block surfaceBlock,
            Block subsurfaceBlock,
            Block deepBlock,
            Block fluidBlock,
            float craterStrength,
            String gasComposition,
            boolean breathable,
            int baseTemperatureC,
            List<Block> primaryOres
    ) {
        this.displayName = displayName;
        this.tier = tier;
        this.spawnWeight = spawnWeight;
        this.irradiated = irradiated;
        this.dimensionTypeKey = ResourceKey.create(Registries.DIMENSION_TYPE, ResourceLocation.fromNamespaceAndPath("planetcraft", dimTypePath));
        this.biomeKey = biomeKey;
        this.surfaceBlock = surfaceBlock;
        this.subsurfaceBlock = subsurfaceBlock;
        this.deepBlock = deepBlock;
        this.fluidBlock = fluidBlock;
        this.craterStrength = craterStrength;
        this.gasComposition = gasComposition;
        this.breathable = breathable;
        this.baseTemperatureC = baseTemperatureC;
        this.primaryOres = primaryOres;
    }

    public static PlanetArchetype rollForTier(Random rng, int tier) {
        List<PlanetArchetype> pool = new ArrayList<>();
        int totalWeight = 0;
        for (PlanetArchetype arch : values()) {
            if (arch.tier == tier) {
                pool.add(arch);
                totalWeight += arch.spawnWeight;
            }
        }
        if (pool.isEmpty()) {
            return METALLIC_CRATER;
        }
        int roll = rng.nextInt(totalWeight);
        int acc = 0;
        for (PlanetArchetype arch : pool) {
            acc += arch.spawnWeight;
            if (roll < acc) {
                return arch;
            }
        }
        return pool.get(0);
    }

    public String displayName() { return displayName; }
    public int tier() { return tier; }
    public boolean irradiated() { return irradiated; }
    public ResourceKey<Biome> biomeKey() { return biomeKey; }
    public ResourceKey<DimensionType> dimensionTypeKey() { return dimensionTypeKey; }
    public Block surfaceBlock() { return surfaceBlock; }
    public Block subsurfaceBlock() { return subsurfaceBlock; }
    public Block deepBlock() { return deepBlock; }
    public Block fluidBlock() { return fluidBlock; }
    public boolean hasFluid() { return fluidBlock != Blocks.AIR; }
    public float craterStrength() { return craterStrength; }
    public String gasComposition() { return gasComposition; }
    public boolean breathable() { return breathable; }
    public int baseTemperatureC() { return baseTemperatureC; }
    public List<Block> primaryOres() { return primaryOres; }
}
