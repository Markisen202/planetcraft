package com.mark.planetcraft.block;

import com.mark.planetcraft.harvest.HarvesterType;
import com.mark.planetcraft.item.HarvesterItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

/** Right-click with a harvester to dock it, sneak-right-click with an empty hand to take it back. */
public class HarvesterLauncherBlock extends BaseEntityBlock {
    public static final MapCodec<HarvesterLauncherBlock> CODEC = simpleCodec(HarvesterLauncherBlock::new);
    public static final BooleanProperty DOCKED = BooleanProperty.create("docked");

    /** Which harvester is docked, for the model. */
    public static final EnumProperty<HarvesterType> MODEL = EnumProperty.create("model", HarvesterType.class);

    public HarvesterLauncherBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(DOCKED, false).setValue(MODEL, HarvesterType.T1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DOCKED, MODEL);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HarvesterLauncherBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof HarvesterItem
                && level.getBlockEntity(pos) instanceof HarvesterLauncherBlockEntity launcher
                && launcher.getHarvester().isEmpty()) {
            if (!level.isClientSide()) launcher.dock(stack.split(1));
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HarvesterLauncherBlockEntity launcher) {
            if (launcher.isFlying()) {
                player.displayClientMessage(Component.translatable("planetcraft.harvester.status.flying"), true);
            } else if (!launcher.getHarvester().isEmpty()) {
                // Only a deliberate sneak-click removes it, so checking on the launcher never stops the flights
                if (player.isSecondaryUseActive()) {
                    player.getInventory().placeItemBackInInventory(launcher.undock());
                } else {
                    player.displayClientMessage(Component.translatable("planetcraft.harvester.docked"), true);
                }
            } else {
                player.displayClientMessage(Component.translatable("planetcraft.harvester.status.no_harvester"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** Cargo stays in the dropped launcher: millions of items must not end up on the ground. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof HarvesterLauncherBlockEntity launcher
                && launcher.holdsItems()) {
            for (ItemStack stack : drops) {
                if (!stack.is(asItem())) continue;
                CompoundTag tag = new CompoundTag();
                launcher.saveCargo(tag, params.getLevel().registryAccess());
                BlockItem.setBlockEntityData(stack, launcher.getType(), tag);
            }
        }
        return drops;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof HarvesterLauncherBlockEntity launcher) {
            // Breaking the launcher must not be a way around the cooldown
            if (launcher.isDevouring()) HarvesterItem.startCooldown(launcher.getHarvester(), level.getGameTime());
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), launcher.getHarvester());
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
