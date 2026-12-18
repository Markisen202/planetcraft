package com.mark.planetcraft.network;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.client.ClientPlanetCache;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C: Syncs the world seed and all scanned planets + probe depths to the client for Star Map / Warp GUIs.
 */
public record SyncScannedPlanetsPayload(long worldSeed, List<Long> planetIds, List<Integer> probeDepths) implements CustomPacketPayload {

    public static final Type<SyncScannedPlanetsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(PlanetCraftMod.MODID, "sync_scanned_planets"));

    public static final StreamCodec<ByteBuf, SyncScannedPlanetsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, SyncScannedPlanetsPayload::worldSeed,
            ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), SyncScannedPlanetsPayload::planetIds,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), SyncScannedPlanetsPayload::probeDepths,
            SyncScannedPlanetsPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(SyncScannedPlanetsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientPlanetCache.update(payload.worldSeed(), payload.planetIds(), payload.probeDepths()));
    }

    public static SyncScannedPlanetsPayload fromMap(long worldSeed, java.util.Map<Long, Integer> scanned) {
        List<Long> ids = new ArrayList<>(scanned.size());
        List<Integer> depths = new ArrayList<>(scanned.size());
        for (var e : scanned.entrySet()) {
            ids.add(e.getKey());
            depths.add(e.getValue());
        }
        return new SyncScannedPlanetsPayload(worldSeed, ids, depths);
    }
}
