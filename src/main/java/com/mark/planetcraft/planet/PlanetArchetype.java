package com.mark.planetcraft.planet;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.DimensionType;

import java.util.List;

/**
 * Distinct non-Overworld planetary archetypes with terrain blocks,
 * fluids, atmosphere, temperature range, and ore pools.
 */
public enum PlanetArchetype {
    SCORCHED_BASALT(
            "Scorched Basalt",
            "planet_hot",
            Blocks.BASALT,
            Blocks.BLACKSTONE,
            Blocks.DEEPSLATE,
            Blocks.LAVA,
            0.35f,
            "CO2 / Sulfur Dioxide (Toxic)",
            false,
            165,
            List.of(Blocks.NETHER_GOLD_ORE, Blocks.NETHER_QUARTZ_ORE, Blocks.DEEPSLATE_COAL_ORE, Blocks.ANCIENT_DEBRIS)
    ),
    CRYSTAL_TUNDRA(
            "Crystal Tundra",
            "planet_cold",
            Blocks.PACKED_ICE,
            Blocks.BLUE_ICE,
            Blocks.DEEPSLATE,
            Blocks.WATER,
            0.25f,
            "Nitrogen / Argon (Unbreathable)",
            false,
            -110,
            List.of(Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.DEEPSLATE_LAPIS_ORE, Blocks.DEEPSLATE_REDSTONE_ORE, Blocks.AMETHYST_BLOCK)
    ),
    SULFUR_DESERT(
            "Sulfur Desert",
            "planet_normal",
            Blocks.END_STONE,
            Blocks.SMOOTH_SANDSTONE,
            Blocks.TERRACOTTA,
            Blocks.AIR,
            0.30f,
            "Sulfur Vapor / Nitrogen",
            false,
            72,
            List.of(Blocks.COPPER_ORE, Blocks.GOLD_ORE, Blocks.REDSTONE_ORE, Blocks.RAW_COPPER_BLOCK)
    ),
    TOXIC_FUNGAL(
            "Toxic Fungal",
            "planet_normal",
            Blocks.MYCELIUM,
            Blocks.MOSS_BLOCK,
            Blocks.DEEPSLATE,
            Blocks.WATER,
            0.20f,
            "Oxygen / Methane (Breathable)",
            true,
            24,
            List.of(Blocks.DEEPSLATE_EMERALD_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.COAL_ORE, Blocks.SLIME_BLOCK)
    ),
    METALLIC_CRATER(
            "Metallic Crater",
            "planet_cold",
            Blocks.TUFF,
            Blocks.ANDESITE,
            Blocks.DEEPSLATE,
            Blocks.AIR,
            0.85f,
            "Trace Vacuum (No Air)",
            false,
            -65,
            List.of(Blocks.DEEPSLATE_IRON_ORE, Blocks.DEEPSLATE_COPPER_ORE, Blocks.RAW_IRON_BLOCK, Blocks.RAW_COPPER_BLOCK)
    ),
    OBSIDIAN_SHATTER(
            "Obsidian Shatter",
            "planet_hot",
            Blocks.OBSIDIAN,
            Blocks.CRYING_OBSIDIAN,
            Blocks.BLACKSTONE,
            Blocks.LAVA,
            0.55f,
            "Superheated Carbon Monoxide",
            false,
            195,
            List.of(Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.AMETHYST_BLOCK, Blocks.NETHER_QUARTZ_ORE, Blocks.DEEPSLATE_GOLD_ORE)
    ),
    AMETHYST_CAVERN(
            "Amethyst World",
            "planet_normal",
            Blocks.CALCITE,
            Blocks.TUFF,
            Blocks.DEEPSLATE,
            Blocks.WATER,
            0.30f,
            "Nitrogen / Oxygen (Breathable)",
            true,
            18,
            List.of(Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.DEEPSLATE_LAPIS_ORE, Blocks.DEEPSLATE_DIAMOND_ORE)
    ),
    RED_RUST_WASTES(
            "Rust Wastes",
            "planet_normal",
            Blocks.RED_SANDSTONE,
            Blocks.RED_TERRACOTTA,
            Blocks.DEEPSLATE,
            Blocks.AIR,
            0.60f,
            "Thin CO2 (Unbreathable)",
            false,
            -25,
            List.of(Blocks.IRON_ORE, Blocks.COPPER_ORE, Blocks.REDSTONE_ORE, Blocks.RAW_IRON_BLOCK)
    );

    private final String displayName;
    private final ResourceKey<DimensionType> dimensionTypeKey;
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
            String dimTypePath,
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
        this.dimensionTypeKey = ResourceKey.create(Registries.DIMENSION_TYPE, ResourceLocation.fromNamespaceAndPath("planetcraft", dimTypePath));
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

    public String displayName() { return displayName; }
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
