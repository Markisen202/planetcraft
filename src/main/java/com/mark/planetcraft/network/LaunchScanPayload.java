package com.mark.planetcraft.network;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.block.LaunchPadBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S: Player requests launching the satellite to scan sector (gx, gz) from LaunchPad at pos.
 */
public record LaunchScanPayload(BlockPos pos, int gx, int gz) implements CustomPacketPayload {

    public static final Type<LaunchScanPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(PlanetCraftMod.MODID, "launch_scan"));

    public static final StreamCodec<ByteBuf, LaunchScanPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, LaunchScanPayload::pos,
            ByteBufCodecs.VAR_INT, LaunchScanPayload::gx,
            ByteBufCodecs.VAR_INT, LaunchScanPayload::gz,
            LaunchScanPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(LaunchScanPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                if (player.level().getBlockEntity(payload.pos()) instanceof LaunchPadBlockEntity be) {
                    be.performScan(player, payload.gx(), payload.gz());
                }
            }
        });
    }
}
