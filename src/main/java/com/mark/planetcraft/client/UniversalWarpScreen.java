package com.mark.planetcraft.client;

import com.mark.planetcraft.menu.UniversalWarpMenu;
import com.mark.planetcraft.network.UniversalWarpPayload;
import com.mark.planetcraft.planet.PlanetConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Destination selector screen for the Universal Warp Pad.
 */
public class UniversalWarpScreen extends AbstractContainerScreen<UniversalWarpMenu> {
    private int scrollOffset = 0;
    private final List<Long> planetIds = new ArrayList<>();

    public UniversalWarpScreen(UniversalWarpMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 240;
        this.imageHeight = 190;
    }

    @Override
    protected void init() {
        super.init();
        rebuildButtons();
    }

    private void rebuildButtons() {
        clearWidgets();
        planetIds.clear();
        planetIds.addAll(ClientPlanetCache.getScannedPlanets().keySet());

        int x = leftPos + 10;
        int y = topPos + 28;

        // Overworld Home button
        addRenderableWidget(Button.builder(Component.literal("Warp to Overworld (Home) - 5,000 FE"), b ->
                PacketDistributor.sendToServer(new UniversalWarpPayload(menu.getBlockPos(), 0L, true))
        ).bounds(x, y, 220, 18).build());

        int maxRows = 5;
        for (int i = 0; i < maxRows; i++) {
            int idx = scrollOffset + i;
            if (idx >= planetIds.size()) break;
            long pid = planetIds.get(idx);
            PlanetConfig cfg = ClientPlanetCache.getConfig(pid);
            String label = String.format("%s (%s) - %,d FE", cfg.name(), cfg.archetype().displayName(), cfg.warpEnergyCost());
            addRenderableWidget(Button.builder(Component.literal(label), b ->
                    PacketDistributor.sendToServer(new UniversalWarpPayload(menu.getBlockPos(), pid, false))
            ).bounds(x, y + 24 + i * 22, 220, 18).build());
        }

        if (planetIds.size() > maxRows) {
            addRenderableWidget(Button.builder(Component.literal("Prev"), b -> {
                if (scrollOffset > 0) {
                    scrollOffset--;
                    rebuildButtons();
                }
            }).bounds(x, topPos + 162, 50, 18).build());
            addRenderableWidget(Button.builder(Component.literal("Next"), b -> {
                if (scrollOffset + maxRows < planetIds.size()) {
                    scrollOffset++;
                    rebuildButtons();
                }
            }).bounds(x + 170, topPos + 162, 50, 18).build());
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF1A1D26);
        g.renderOutline(leftPos, topPos, imageWidth, imageHeight, 0xFFA855F7);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, "Universal Warp Pad", 10, 8, 0xE9D5FF, false);
        g.drawString(this.font, String.format("Energy: %,d / %,d FE", menu.getEnergy(), menu.getMaxEnergy()), 10, 18, 0x38BDF8, false);
    }
}
