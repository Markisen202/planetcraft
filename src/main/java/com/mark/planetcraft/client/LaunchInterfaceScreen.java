package com.mark.planetcraft.client;

import com.mark.planetcraft.block.HarvesterStatus;
import com.mark.planetcraft.harvest.HarvesterType;
import com.mark.planetcraft.menu.LaunchInterfaceMenu;
import com.mark.planetcraft.menu.MachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

public class LaunchInterfaceScreen extends AbstractContainerScreen<LaunchInterfaceMenu> {
    private ModGuiUtils.TechButton toggle;

    public LaunchInterfaceScreen(LaunchInterfaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 190;
    }

    @Override
    protected void init() {
        super.init();
        toggle = addRenderableWidget(new ModGuiUtils.TechButton(leftPos + 32, topPos + 74, 136, 18, Component.empty(),
                button -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, LaunchInterfaceMenu.BUTTON_TOGGLE),
                0xFFA855F7));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        String label = menu.running() ? "planetcraft.harvester.stop" : "planetcraft.harvester.start";
        if (menu.harvester() == HarvesterType.T4) {
            label = menu.status() == HarvesterStatus.CONFIRM ? "planetcraft.harvester.devour.confirm" : "planetcraft.harvester.devour";
        }
        toggle.setMessage(Component.translatable(label));
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ModGuiUtils.drawPanel(g, leftPos, topPos, imageWidth, imageHeight, 0xFFA855F7);
        ModGuiUtils.drawSlotFrame(g, leftPos + 7, topPos + 27);
        ModGuiUtils.drawSlotFrame(g, leftPos + 7, topPos + 51);
        ModGuiUtils.drawInsetBox(g, leftPos + 32, topPos + 58, 136, 8, ModGuiUtils.BG_INSET, ModGuiUtils.BORDER_LIGHT);
        int filled = 134 * menu.progress() / 1000;
        g.fill(leftPos + 33, topPos + 59, leftPos + 33 + filled, topPos + 65, 0xFFA855F7);
        ModGuiUtils.drawPlayerInventorySlots(g, leftPos + MachineMenu.INV_X, topPos + MachineMenu.INV_Y);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, 8, 7, 0xFFE2E8F0, false);
        HarvesterType harvester = menu.harvester();
        String variant = harvester == null || harvester == HarvesterType.T1 ? "" : "." + harvester.getSerializedName();
        Component status = switch (menu.status()) {
            case FLYING -> countdown("planetcraft.harvester.returns");
            case COOLDOWN -> countdown("planetcraft.harvester.status.cooldown");
            case DEVOURING -> countdown("planetcraft.harvester.status.devouring.left");
            // Chemical fuel depends on the distance, so say how much this flight takes
            case NO_FUEL -> !variant.isEmpty()
                    ? Component.translatable("planetcraft.harvester.status.no_fuel" + variant, buckets(menu.fuelStored()), buckets(menu.fuelNeeded()))
                    : menu.status().text();
            case WRONG_TIER -> Component.translatable(
                    "planetcraft.harvester.status." + menu.status().name().toLowerCase(Locale.ROOT) + variant);
            default -> menu.status().text();
        };
        g.drawString(font, status, 32, 27, 0xFFE2E8F0, false);
        g.drawString(font, Component.translatable("planetcraft.harvester.columns", menu.minedColumns()), 32, 37, 0xFF94A3B8, false);
        g.drawString(font, Component.translatable("planetcraft.harvester.cargo", menu.cargoItems()), 32, 47, 0xFF94A3B8, false);
        g.drawString(font, Component.translatable(harvester == null ? "planetcraft.harvester.slots.none" : "planetcraft.harvester.slots" + variant), 8, 96, 0xFF64748B, false);
    }

    private static String buckets(int millibuckets) {
        return String.format(Locale.ROOT, "%.1f", millibuckets / 1000.0);
    }

    private Component countdown(String key) {
        return Component.translatable(key, menu.secondsLeft() / 60, menu.secondsLeft() % 60);
    }
}
