package com.mark.planetcraft.storage;

import appeng.api.implementations.items.ISpatialStorageCell;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import javax.annotation.Nullable;
import java.math.BigInteger;
import java.util.UUID;

/** AE2 spatial storage cells used as planetary storage drives. */
public final class PlanetCells {
    private static final String TAG_ID = "PlanetStorageId";

    // Sized to hold every block of a planet of the matching tier (area x ~150 layers)
    private static final BigInteger CAPACITY_2 = BigInteger.valueOf(35_000_000_000L);      // T1
    private static final BigInteger CAPACITY_16 = BigInteger.valueOf(650_000_000_000L);    // T2
    private static final BigInteger CAPACITY_128 = BigInteger.valueOf(10_000_000_000_000L); // T3 and T4

    private PlanetCells() {
    }

    /** Only spatial cells that do not already hold a captured region of space. */
    public static boolean isUsable(ItemStack stack) {
        return stack.getItem() instanceof ISpatialStorageCell cell
                && cell.isSpatialStorage(stack)
                && cell.getAllocatedPlotId(stack) < 0;
    }

    public static BigInteger capacity(ItemStack stack) {
        if (!(stack.getItem() instanceof ISpatialStorageCell cell)) return BigInteger.ZERO;
        int dim = cell.getMaxStoredDim(stack);
        return dim <= 2 ? CAPACITY_2 : dim <= 16 ? CAPACITY_16 : CAPACITY_128;
    }

    @Nullable
    public static UUID id(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return null;
        CompoundTag tag = data.copyTag();
        return tag.hasUUID(TAG_ID) ? tag.getUUID(TAG_ID) : null;
    }

    public static UUID ensureId(ItemStack stack) {
        UUID existing = id(stack);
        if (existing != null) return existing;
        UUID created = UUID.randomUUID();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putUUID(TAG_ID, created));
        return created;
    }
}
