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
            List.of(
                    "minecraft:deepslate_iron_ore",
                    "minecraft:deepslate_copper_ore",
                    "minecraft:deepslate_coal_ore",
                    "minecraft:deepslate_redstone_ore",
                    "minecraft:deepslate_lapis_ore",
                    "alltheores:tin_ore",
                    "alltheores:lead_ore"
            )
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
            List.of(
                    "minecraft:gold_ore",
                    "minecraft:raw_gold_block",
                    "alltheores:silver_ore",
                    "alltheores:nickel_ore",
                    "alltheores:aluminum_ore"
            )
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
            List.of(
                    "minecraft:nether_quartz_ore",
                    "minecraft:deepslate_lapis_ore",
                    "minecraft:deepslate_diamond_ore",
                    "minecraft:amethyst_block"
            )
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
            List.of(
                    "minecraft:iron_ore",
                    "minecraft:copper_ore",
                    "minecraft:gold_ore",
                    "minecraft:redstone_ore",
                    "minecraft:raw_iron_block"
            )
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
            List.of(
                    "ae2:quartz_block",
                    "ae2:fluix_block",
                    "minecraft:deepslate_diamond_ore",
                    "minecraft:deepslate_emerald_ore",
                    "minecraft:amethyst_block",
                    "minecraft:budding_amethyst"
            )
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
            List.of(
                    "alltheores:sulfur_ore",
                    "alltheores:salt_ore",
                    "minecraft:copper_ore",
                    "minecraft:gold_ore",
                    "minecraft:raw_copper_block"
            )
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
            List.of(
                    "minecraft:deepslate_emerald_ore",
                    "minecraft:deepslate_redstone_ore",
                    "minecraft:shroomlight",
                    "minecraft:warped_wart_block",
                    "alltheores:fluorite_ore"
            )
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
            List.of(
                    "alltheores:platinum_ore",
                    "alltheores:osmium_ore",
                    "minecraft:glowstone",
                    "minecraft:ancient_debris",
                    "minecraft:magma_block"
            )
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
            List.of(
                    "minecraft:nether_gold_ore",
                    "minecraft:nether_quartz_ore",
                    "minecraft:ancient_debris",
                    "minecraft:gilded_blackstone",
                    "minecraft:glowstone",
                    "minecraft:shroomlight"
            )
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
            List.of(
                    "alltheores:uranium_ore",
                    "alltheores:lead_ore",
                    "alltheores:fluorite_ore",
                    "alltheores:iridium_ore"
            )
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
            List.of(
                    "minecraft:prismarine",
                    "minecraft:sea_lantern",
                    "ae2:quartz_block",
                    "alltheores:platinum_ore"
            )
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
            List.of(
                    "alltheores:platinum_ore",
                    "alltheores:iridium_ore",
                    "alltheores:osmium_ore",
                    "alltheores:nickel_ore",
                    "alltheores:silver_ore"
            )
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
            List.of(
                    "alltheores:uranium_ore",
                    "alltheores:lead_ore",
                    "minecraft:ancient_debris",
                    "minecraft:glowstone"
            )
    ),
    VOID_EXPANSE(
            "Singularity Frontier",
            4, 3, true,
            "planet_void",
            Biomes.END_HIGHLANDS,
            Blocks.OBSIDIAN,
            Blocks.CRYING_OBSIDIAN,
            Blocks.END_STONE,
            Blocks.AIR,
            0.40f,
            "Ambient Void Radiation (No Air)",
            false,
            -140,
            List.of(
                    "ae2:quartz_block",
                    "ae2:fluix_block",
                    "alltheores:platinum_ore",
                    "alltheores:iridium_ore",
                    "alltheores:uranium_ore",
                    "alltheores:osmium_ore"
            )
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
    private final List<String> resourceIds;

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
            List<String> resourceIds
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
        this.resourceIds = resourceIds;
    }

    public PlanetTerrain.Style terrain() {
        return switch (this) {
            case SHATTERED_ASTEROID -> PlanetTerrain.Style.ISLANDS;
            case AMETHYST_CAVERN -> PlanetTerrain.Style.SPIRES;
            case VOID_EXPANSE -> PlanetTerrain.Style.PLATEAUS;
            default -> PlanetTerrain.Style.ROLLING;
        };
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
    public List<String> resourceIds() { return resourceIds; }
}
