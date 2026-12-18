package com.mark.planetcraft.harvest;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

import java.util.Locale;

/** What the harvester models differ in: planets, fuel, flight time, cooldown and how much they mine. */
public enum HarvesterType implements StringRepresentable {
    /** T1 planets, one uranium ingot, a row of 16 columns per flight. */
    T1(1, 1, 0, 1, 0, Area.COLUMN),
    /** T1 and T2 planets, fissile fuel by distance, a whole chunk per flight, there and back plus 2 minutes of rest. */
    T2(2, 1000, 100, 2, 2 * 60 * 20, Area.CHUNK),
    /** T1 to T3 planets, D-T fuel by distance, a square of 16x16 chunks per flight, 4 s per LY and 5 minutes of rest. */
    T3(3, 1000, 20, 4, 5 * 60 * 20, Area.SQUARE),
    /** Any planet, whole, and destroys it. 9000 mB of antimatter, no flight time, 30 minutes of rest. */
    T4(4, 9000, 0, 0, 30 * 60 * 20, Area.PLANET);

    public enum Area { COLUMN, CHUNK, SQUARE, PLANET }

    public static final int T1_COLUMNS = 16;

    public static final TagKey<Item> URANIUM =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "ingots/uranium"));
    // Matched by id, so neither Mekanism nor Applied Mekanistics is needed to compile
    private static final ResourceLocation CHEMICAL_KEYS = ResourceLocation.fromNamespaceAndPath("appmek", "chemical");
    private static final ResourceLocation FISSILE_FUEL = ResourceLocation.fromNamespaceAndPath("mekanism", "fissile_fuel");
    private static final ResourceLocation FUSION_FUEL = ResourceLocation.fromNamespaceAndPath("mekanismgenerators", "fusion_fuel");

    private static final ResourceLocation ANTIMATTER = ResourceLocation.fromNamespaceAndPath("mekanism", "antimatter");

    private final int maxPlanetTier;
    private final long fuelPerFlight;
    private final long fuelPerLy;
    private final int flightFactor;
    private final int cooldownTicks;
    private final Area area;

    HarvesterType(int maxPlanetTier, long fuelPerFlight, long fuelPerLy, int flightFactor, int cooldownTicks, Area area) {
        this.maxPlanetTier = maxPlanetTier;
        this.fuelPerFlight = fuelPerFlight;
        this.fuelPerLy = fuelPerLy;
        this.flightFactor = flightFactor;
        this.cooldownTicks = cooldownTicks;
        this.area = area;
    }

    public boolean canMine(int planetTier) { return planetTier <= maxPlanetTier; }
    /** Items, or millibuckets for chemicals, burnt for a flight to a planet that far away. */
    public long fuelFor(int distanceLy) { return fuelPerFlight + fuelPerLy * distanceLy; }
    public int flightFactor() { return flightFactor; }
    public int cooldownTicks() { return cooldownTicks; }
    public Area area() { return area; }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean isFuel(AEKey key) {
        return switch (this) {
            case T1 -> key instanceof AEItemKey item && item.getReadOnlyStack().is(URANIUM);
            case T2 -> isChemical(key, FISSILE_FUEL);
            case T3 -> isChemical(key, FUSION_FUEL);
            case T4 -> isChemical(key, ANTIMATTER);
        };
    }

    private static boolean isChemical(AEKey key, ResourceLocation chemical) {
        return key.getType().getId().equals(CHEMICAL_KEYS) && key.getId().equals(chemical);
    }
}
