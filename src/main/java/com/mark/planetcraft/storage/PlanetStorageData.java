package com.mark.planetcraft.storage;

import appeng.api.stacks.AEItemKey;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Contents of one planetary storage rack. The rack only carries the UUID; quantities live
 * server side as BigInteger, one file per rack, loaded on first use.
 */
public class PlanetStorageData extends SavedData {
    private final Map<AEItemKey, BigInteger> contents = new LinkedHashMap<>();
    private final ListTag unreadable = new ListTag();
    private BigInteger total = BigInteger.ZERO;

    public static PlanetStorageData get(MinecraftServer server, UUID id) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(PlanetStorageData::new, PlanetStorageData::load),
                "planetcraft_storage_" + id);
    }

    private static PlanetStorageData load(CompoundTag tag, HolderLookup.Provider registries) {
        PlanetStorageData data = new PlanetStorageData();
        for (Tag element : tag.getList("Contents", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            BigInteger amount = new BigInteger(entry.getByteArray("Amount"));
            AEItemKey key = AEItemKey.fromTag(registries, entry.getCompound("Key"));
            if (key == null) {
                // Item from a removed mod: keep it on disk instead of destroying it
                data.unreadable.add(entry.copy());
            } else {
                data.contents.merge(key, amount, BigInteger::add);
            }
            data.total = data.total.add(amount);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        contents.forEach((key, amount) -> {
            CompoundTag entry = new CompoundTag();
            entry.put("Key", key.toTag(registries));
            entry.putByteArray("Amount", amount.toByteArray());
            list.add(entry);
        });
        unreadable.forEach(entry -> list.add(entry.copy()));
        tag.put("Contents", list);
        return tag;
    }

    public Map<AEItemKey, BigInteger> contents() { return contents; }

    public BigInteger total() { return total; }

    public long insert(AEItemKey key, long amount, BigInteger capacity, boolean simulate) {
        long accepted = capacity.subtract(total).max(BigInteger.ZERO).min(BigInteger.valueOf(amount)).longValue();
        if (accepted > 0 && !simulate) {
            contents.merge(key, BigInteger.valueOf(accepted), BigInteger::add);
            total = total.add(BigInteger.valueOf(accepted));
            setDirty();
        }
        return accepted;
    }

    /** Moves everything another store holds into this one, ignoring capacity. */
    public void absorb(PlanetStorageData other) {
        if (other == this || other.total.signum() == 0 && other.unreadable.isEmpty()) return;
        other.contents.forEach((key, amount) -> contents.merge(key, amount, BigInteger::add));
        unreadable.addAll(other.unreadable);
        total = total.add(other.total);
        other.contents.clear();
        other.unreadable.clear();
        other.total = BigInteger.ZERO;
        setDirty();
        other.setDirty();
    }

    /** Moves up to {@code limit} items into another store and returns how many went. */
    public BigInteger moveTo(PlanetStorageData other, BigInteger limit) {
        BigInteger moved = BigInteger.ZERO;
        var entries = contents.entrySet().iterator();
        while (entries.hasNext() && moved.compareTo(limit) < 0) {
            var entry = entries.next();
            BigInteger taken = entry.getValue().min(limit.subtract(moved));
            other.contents.merge(entry.getKey(), taken, BigInteger::add);
            BigInteger left = entry.getValue().subtract(taken);
            if (left.signum() == 0) entries.remove();
            else entry.setValue(left);
            moved = moved.add(taken);
        }
        if (moved.signum() > 0) {
            total = total.subtract(moved);
            other.total = other.total.add(moved);
            setDirty();
            other.setDirty();
        }
        return moved;
    }

    public long extract(AEItemKey key, long amount, boolean simulate) {
        BigInteger stored = contents.get(key);
        if (stored == null) return 0;
        BigInteger taken = stored.min(BigInteger.valueOf(amount));
        if (!simulate) {
            BigInteger left = stored.subtract(taken);
            if (left.signum() == 0) contents.remove(key);
            else contents.put(key, left);
            total = total.subtract(taken);
            setDirty();
        }
        return taken.longValue();
    }
}
