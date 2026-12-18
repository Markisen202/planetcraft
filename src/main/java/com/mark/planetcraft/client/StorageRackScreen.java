package com.mark.planetcraft.client;

import com.mark.planetcraft.block.StorageRackBlockEntity;
import com.mark.planetcraft.menu.MachineMenu;
import com.mark.planetcraft.menu.StorageRackMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class StorageRackScreen extends AbstractContainerScreen<StorageRackMenu> {
    public StorageRackScreen(StorageRackMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 190;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot != null && hoveredSlot.index < StorageRackBlockEntity.SLOTS
                && !hoveredSlot.mayPickup(minecraft.player)) {
            lines = new ArrayList<>(lines);
            lines.add(Component.translatable("planetcraft.rack.locked").withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ModGuiUtils.drawPanel(g, leftPos, topPos, imageWidth, imageHeight, 0xFF38BDF8);
        for (int i = 0; i < 9; i++) {
            ModGuiUtils.drawSlotFrame(g, leftPos + 61 + (i % 3) * 18, topPos + 27 + (i / 3) * 18);
        }
        ModGuiUtils.drawPlayerInventorySlots(g, leftPos + MachineMenu.INV_X, topPos + MachineMenu.INV_Y);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 7, 0xFFE2E8F0, false);
        boolean online = menu.online();
        Component pool = online
                ? Component.translatable("planetcraft.rack.pool", amount(menu.stored()), amount(menu.capacity()))
                : Component.translatable("planetcraft.rack.offline");
        g.drawString(font, pool, 8, 85, online ? 0xFF94A3B8 : 0xFFF87171, false);
        drawFill(g, online && menu.capacity() > 0 ? Math.min(1.0, (double) menu.stored() / menu.capacity()) : 0, online);
    }

    private void drawFill(GuiGraphics g, double fill, boolean online) {
        ModGuiUtils.drawInsetBox(g, 8, 95, 160, 11, ModGuiUtils.BG_INSET, ModGuiUtils.BORDER_LIGHT);
        int width = (int) Math.round(158 * fill);
        g.fill(9, 96, 9 + width, 105, fill < 0.9 ? 0xFF0369A1 : 0xFFB91C1C);
        if (!online) return;
        String percent = String.format(Locale.ROOT, "%.1f%%", fill * 100);
        g.drawString(font, percent, 88 - font.width(percent) / 2, 97, 0xFFFFFFFF, false);
    }

    private static String amount(long items) {
        String[] units = {"", " k", " M", " G", " T", " P", " E"};
        double value = items;
        int unit = 0;
        while (value >= 1000 && unit < units.length - 1) {
            value /= 1000;
            unit++;
        }
        return (unit == 0 ? Long.toString(items) : String.format(Locale.ROOT, "%.2f", value)) + units[unit];
    }
}
