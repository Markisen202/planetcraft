package com.mark.planetcraft.network;

import com.mark.planetcraft.PlanetCraftMod;
import com.mark.planetcraft.block.UniversalWarpPadBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S: Player requests warping from a Universal Warp Pad to planetId (or Overworld).
 */
public record UniversalWarpPayload(BlockPos pos, long planetId, boolean toOverworld) implements CustomPacketPayload {

    public static final Type<UniversalWarpPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(PlanetCraftMod.MODID, "universal_warp"));

    public static final StreamCodec<ByteBuf, UniversalWarpPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, UniversalWarpPayload::pos,
            ByteBufCodecs.VAR_LONG, UniversalWarpPayload::planetId,
            ByteBufCodecs.BOOL, UniversalWarpPayload::toOverworld,
            UniversalWarpPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(UniversalWarpPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                if (player.level().getBlockEntity(payload.pos()) instanceof UniversalWarpPadBlockEntity be) {
                    be.warpPlayer(player, payload.planetId(), payload.toOverworld());
                }
            }
        });
    }
}
