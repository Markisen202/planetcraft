package com.mark.planetcraft.block;

import com.mark.planetcraft.network.SyncScannedPlanetsPayload;
import com.mark.planetcraft.planet.PlanetSavedData;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;

/**
 * Universal Warp Pad: endgame Vibranium/Unobtainium teleporter that can warp to any
 * scanned planet (or Overworld) using FE proportional to distance.
 */
public class UniversalWarpPadBlock extends BaseEntityBlock {
    public static final MapCodec<UniversalWarpPadBlock> CODEC = simpleCodec(UniversalWarpPadBlock::new);

    public UniversalWarpPadBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new UniversalWarpPadBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof UniversalWarpPadBlockEntity be) {
            long seed = serverPlayer.server.getWorldData().worldGenOptions().seed();
            PlanetSavedData saved = PlanetSavedData.get(serverPlayer.server.overworld());
            PacketDistributor.sendToPlayer(serverPlayer, SyncScannedPlanetsPayload.fromMap(seed, saved.getScannedPlanets()));
            serverPlayer.openMenu(be, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
