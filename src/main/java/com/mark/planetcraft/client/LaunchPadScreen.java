package com.mark.planetcraft.client;

import com.mark.planetcraft.menu.LaunchPadMenu;
import com.mark.planetcraft.network.BindPlanetCardPayload;
import com.mark.planetcraft.network.LaunchScanPayload;
import com.mark.planetcraft.planet.PlanetConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.stream.Collectors;

/**
 * Interactive Star Map screen for the Launch Pad:
 * - Centered on Overworld (0, 0) by default
 * - Displays scan range circle based on Satellite charge
 * - Reveals gas composition & surface material on scan, plus underground ores when probed
 */
public class LaunchPadScreen extends AbstractContainerScreen<LaunchPadMenu> {
    private static final int MAP_X = 34;
    private static final int MAP_Y = 18;
    private static final int MAP_W = 120;
    private static final int MAP_H = 120;
    private static final int CELL = 10; // 10px per galaxy sector

    private int selectedGx = 1;
    private int selectedGz = 0;

    public LaunchPadScreen(LaunchPadMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 280;
        this.imageHeight = 232;
        this.inventoryLabelX = 60;
        this.inventoryLabelY = 138;
    }

    @Override
    protected void init() {
        super.init();
        int bx = leftPos + 162;
        addRenderableWidget(Button.builder(Component.literal("Launch Scan"), b ->
                PacketDistributor.sendToServer(new LaunchScanPayload(menu.getBlockPos(), selectedGx, selectedGz))
        ).bounds(bx, topPos + 106, 108, 16).build());

        addRenderableWidget(Button.builder(Component.literal("Bind Card"), b -> {
            long id = PlanetConfig.idFromSector(selectedGx, selectedGz);
            PacketDistributor.sendToServer(new BindPlanetCardPayload(menu.getBlockPos(), id, selectedGx == 0 && selectedGz == 0));
        }).bounds(bx, topPos + 124, 53, 16).build());

        addRenderableWidget(Button.builder(Component.literal("Home Card"), b ->
                PacketDistributor.sendToServer(new BindPlanetCardPayload(menu.getBlockPos(), 0L, true))
        ).bounds(bx + 55, topPos + 124, 53, 16).build());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int mx = leftPos + MAP_X;
        int my = topPos + MAP_Y;
        if (mouseX >= mx && mouseX < mx + MAP_W && mouseY >= my && mouseY < my + MAP_H) {
            int centerX = mx + MAP_W / 2;
            int centerY = my + MAP_H / 2;
            selectedGx = (int) Math.round((mouseX - centerX) / (double) CELL);
            selectedGz = (int) Math.round((mouseY - centerY) / (double) CELL);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        // Main panel background
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF1A1D26);
        g.renderOutline(x, y, imageWidth, imageHeight, 0xFF475569);

        // Machine slot backgrounds + labels
        for (int i = 0; i < 3; i++) {
            int sx = x + 7;
            int sy = y + 21 + i * 22;
            g.fill(sx, sy, sx + 18, sy + 18, 0xFF0F172A);
            g.renderOutline(sx, sy, 18, 18, 0xFF334155);
        }

        // Player inventory slot grid background
        g.fill(x + 58, y + 146, x + 224, y + 224, 0xFF111827);

        // Star Map box
        int mx = x + MAP_X;
        int my = y + MAP_Y;
        g.fill(mx, my, mx + MAP_W, my + MAP_H, 0xFF050811);
        g.renderOutline(mx, my, MAP_W, MAP_H, 0xFF38BDF8);

        int cx = mx + MAP_W / 2;
        int cy = my + MAP_H / 2;

        // Draw Overworld at center (0,0)
        g.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFF22C55E);

        // Draw scanned planets
        for (var entry : ClientPlanetCache.getScannedPlanets().entrySet()) {
            long pid = entry.getKey();
            int depth = entry.getValue();
            int gx = PlanetConfig.sectorXFromId(pid);
            int gz = PlanetConfig.sectorZFromId(pid);
            int px = cx + gx * CELL;
            int py = cy + gz * CELL;
            if (px >= mx + 2 && px <= mx + MAP_W - 3 && py >= my + 2 && py <= my + MAP_H - 3) {
                int color = depth > 0 ? 0xFFFACC15 : 0xFF38BDF8;
                g.fill(px - 2, py - 2, px + 3, py + 3, color);
            }
        }

        // Selection reticle
        int sx = cx + selectedGx * CELL;
        int sy = cy + selectedGz * CELL;
        if (sx >= mx + 2 && sx <= mx + MAP_W - 3 && sy >= my + 2 && sy <= my + MAP_H - 3) {
            g.renderOutline(sx - 4, sy - 4, 9, 9, 0xFFF43F5E);
        }

        // Telemetry panel
        g.fill(x + 160, y + 18, x + 272, y + 102, 0xFF0F172A);
        g.renderOutline(x + 160, y + 18, 112, 84, 0xFF334155);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, "Launch Pad - Star Map", 8, 6, 0xE2E8F0, false);
        g.drawString(this.font, "Sat", 9, 13, 0x94A3B8, false);
        g.drawString(this.font, String.format("Range: %,d LY", menu.getAvailableRangeLy()), 8, 92, 0x38BDF8, false);
        g.drawString(this.font, String.format("Probe: %dm", menu.getProbeDepth()), 8, 102, 0xFACC15, false);

        // Telemetry text
        int tx = 164;
        int ty = 22;
        if (selectedGx == 0 && selectedGz == 0) {
            g.drawString(this.font, "Overworld (0, 0)", tx, ty, 0x22C55E, false);
            g.drawString(this.font, "Home Planet", tx, ty + 12, 0xCBD5E1, false);
            g.drawString(this.font, "Breathable / 20C", tx, ty + 24, 0x94A3B8, false);
        } else {
            long pid = PlanetConfig.idFromSector(selectedGx, selectedGz);
            Integer depth = ClientPlanetCache.getProbeDepth(pid);
            int distLy = Math.max(100, (int) Math.round(Math.hypot(selectedGx, selectedGz) * 120.0));
            if (depth == null) {
                g.drawString(this.font, "Sector (" + selectedGx + "," + selectedGz + ")", tx, ty, 0xE2E8F0, false);
                g.drawString(this.font, "Dist: " + distLy + " LY", tx, ty + 12, 0x94A3B8, false);
                g.drawString(this.font, "Unscanned", tx, ty + 24, 0xF87171, false);
                g.drawString(this.font, "Cost: " + (distLy * 200) + " FE", tx, ty + 36, 0x38BDF8, false);
            } else {
                PlanetConfig cfg = ClientPlanetCache.getConfig(pid);
                g.drawString(this.font, cfg.name(), tx, ty, 0x38BDF8, false);
                g.drawString(this.font, cfg.archetype().displayName(), tx, ty + 11, 0xE2E8F0, false);
                g.drawString(this.font, String.format("%dx%d | %.2fg | %dC", cfg.sizeBlocks(), cfg.sizeBlocks(), cfg.gravity(), cfg.temperatureC()), tx, ty + 22, 0x94A3B8, false);
                g.drawString(this.font, "Gas: " + truncate(cfg.archetype().gasComposition(), 16), tx, ty + 33, 0xA5F3FC, false);
                g.drawString(this.font, "Surf: " + truncate(cfg.archetype().surfaceBlock().getName().getString(), 15), tx, ty + 44, 0xCBD5E1, false);
                if (depth <= 0) {
                    g.drawString(this.font, "Ores: Needs Probe", tx, ty + 55, 0xF87171, false);
                } else {
                    String ores = cfg.archetype().primaryOres().stream()
                            .limit(2)
                            .map(b -> b.getName().getString().replace("Deepslate ", "").replace(" Ore", ""))
                            .collect(Collectors.joining(", "));
                    g.drawString(this.font, "Probed " + depth + "m (" + cfg.oreMultiplier() + "x)", tx, ty + 55, 0xFACC15, false);
                    g.drawString(this.font, truncate(ores, 18), tx, ty + 66, 0x86EFAC, false);
                }
            }
        }
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 2) + "..";
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }
}
