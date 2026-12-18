package com.mark.planetcraft.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/** Block with a ticking block entity, a menu and an inventory that drops when broken. */
public class MachineBlock<T extends BlockEntity & MenuProvider> extends BaseEntityBlock {
    private final BiFunction<BlockPos, BlockState, T> factory;
    private final Supplier<BlockEntityType<T>> type;
    private final BlockEntityTicker<T> ticker;
    private final Function<T, IItemHandler> inventory;

    public MachineBlock(Properties properties, BiFunction<BlockPos, BlockState, T> factory, Supplier<BlockEntityType<T>> type,
                        BlockEntityTicker<T> ticker, Function<T, IItemHandler> inventory) {
        super(properties);
        this.factory = factory;
        this.type = type;
        this.ticker = ticker;
        this.inventory = inventory;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new MachineBlock<>(p, factory, type, ticker, inventory));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return factory.apply(pos, state);
    }

    @Override
    public <E extends BlockEntity> BlockEntityTicker<E> getTicker(Level level, BlockState state, BlockEntityType<E> entityType) {
        return level.isClientSide() ? null : createTickerHelper(entityType, type.get(), ticker);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof MenuProvider provider) {
            player.openMenu(provider, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @SuppressWarnings("unchecked")
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof BlockEntity be && be.getType() == type.get()) {
            IItemHandler items = inventory.apply((T) be);
            for (int i = 0; i < items.getSlots(); i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
