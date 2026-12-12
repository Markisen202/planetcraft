package com.mark.planetcraft.network;

import com.mark.planetcraft.PlanetCraftMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Notifies clients about dynamically created planet dimensions so client-side
 * dimension tracking stays synchronized.
 */
public record SyncPlanetDimensionPayload(ResourceLocation dimensionId) implements CustomPacketPayload {

    public static final Type<SyncPlanetDimensionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(PlanetCraftMod.MODID, "sync_planet_dimension"));

    public static final StreamCodec<ByteBuf, SyncPlanetDimensionPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC,
            SyncPlanetDimensionPayload::dimensionId,
            SyncPlanetDimensionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(SyncPlanetDimensionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null) {
                ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, payload.dimensionId());
                mc.getConnection().levels().add(key);
            }
        });
    }
}
