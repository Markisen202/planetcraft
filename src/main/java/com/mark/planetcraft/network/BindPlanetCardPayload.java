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
 * C2S: Writes the selected planetId (or Overworld if bindOverworld=true) to the Data Card in the Launch Pad.
 */
public record BindPlanetCardPayload(BlockPos pos, long planetId, boolean bindOverworld) implements CustomPacketPayload {

    public static final Type<BindPlanetCardPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(PlanetCraftMod.MODID, "bind_planet_card"));

    public static final StreamCodec<ByteBuf, BindPlanetCardPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BindPlanetCardPayload::pos,
            ByteBufCodecs.VAR_LONG, BindPlanetCardPayload::planetId,
            ByteBufCodecs.BOOL, BindPlanetCardPayload::bindOverworld,
            BindPlanetCardPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(BindPlanetCardPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                if (player.level().getBlockEntity(payload.pos()) instanceof LaunchPadBlockEntity be) {
                    be.bindDataCard(player, payload.planetId(), payload.bindOverworld());
                }
            }
        });
    }
}
