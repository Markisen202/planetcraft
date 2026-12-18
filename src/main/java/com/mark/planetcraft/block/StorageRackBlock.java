package com.mark.planetcraft.block;

import com.mark.planetcraft.PlanetCraftMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;

/** Keeps its cells and stored items when broken, like a shulker box. */
public class StorageRackBlock extends MachineBlock<StorageRackBlockEntity> {
    public StorageRackBlock(Properties properties) {
        // The empty handler: nothing falls out of a broken rack, the loot table puts it in the item
        super(properties, StorageRackBlockEntity::new, () -> PlanetCraftMod.STORAGE_RACK_BE.get(),
                StorageRackBlockEntity::serverTick, rack -> new ItemStackHandler(0));
    }

    /** Creative breaking runs no loot table, which would lose a filled rack. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.isCreative() && level.getBlockEntity(pos) instanceof StorageRackBlockEntity rack) {
            ItemStack stack = new ItemStack(this);
            stack.applyComponents(rack.collectComponents());
            if (!stack.getComponentsPatch().isEmpty()) popResource(level, pos, stack);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        long cells = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyStream().count();
        if (cells > 0) lines.add(Component.translatable("planetcraft.rack.item_cells", cells).withStyle(ChatFormatting.AQUA));
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.contains(StorageRackBlockEntity.TAG_AMOUNT)) {
            lines.add(Component.translatable("planetcraft.rack.item_stored", tag.getString(StorageRackBlockEntity.TAG_AMOUNT))
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
