package com.mark.planetcraft.storage;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import net.minecraft.network.chat.Component;

import java.math.BigInteger;

/** AE2 view of one planetary storage rack. */
public record CellStorage(PlanetStorageData data, BigInteger capacity) implements MEStorage {
    /** AE2 counts in long and adds storages together, so report far below Long.MAX_VALUE. */
    private static final BigInteger REPORT_LIMIT = BigInteger.ONE.shiftLeft(52);

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        return what instanceof AEItemKey key ? data.insert(key, amount, capacity, mode == Actionable.SIMULATE) : 0;
    }

    @Override
    public long extract(AEKey what, long amount, Actionable mode, IActionSource source) {
        return what instanceof AEItemKey key ? data.extract(key, amount, mode == Actionable.SIMULATE) : 0;
    }

    @Override
    public boolean isPreferredStorageFor(AEKey what, IActionSource source) {
        return what instanceof AEItemKey key && data.contents().containsKey(key);
    }

    @Override
    public void getAvailableStacks(KeyCounter out) {
        data.contents().forEach((key, amount) -> out.add(key, amount.min(REPORT_LIMIT).longValue()));
    }

    @Override
    public Component getDescription() {
        return Component.translatable("block.planetcraft.planetary_storage_rack");
    }
}
