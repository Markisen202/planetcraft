package com.mark.planetcraft.client;

import com.mark.planetcraft.block.LaunchPadBlockEntity;
import com.mark.planetcraft.menu.LaunchPadMenu;
import com.mark.planetcraft.network.BindPlanetCardPayload;
import com.mark.planetcraft.network.LaunchScanPayload;
import com.mark.planetcraft.planet.PlanetConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Interactive Star Map screen for the Launch Pad:
 * - Zoomable & pannable 2D galaxy map centered on Overworld (0, 0)
 * - Displays live Satellite scan radius circle
 * - Radius-based scanning discovers all planets within range
 * - Scrollable, word-wrapped telemetry panel showing all discovered data & ores
 */
public class LaunchPadScreen extends AbstractContainerScreen<LaunchPadMenu> {
    private static final int BAR_X = 8;
    private static final int BAR_Y = 26;
    private static final int BAR_W = 10;
    private static final int BAR_H = 128;

    private static final int MAP_X = 50;
    private static final int MAP_Y = 26;
    private static final int MAP_W = 138;
    private static final int MAP_H = 128;

    private static final int INFO_X = 194;
    private static final int INFO_Y = 26;
    private static final int INFO_W = 138;
    private static final int INFO_H = 90;

    private static final int INV_X = 89;
    private static final int INV_Y = 166;

    private long selectedPlanetId = 0L; // 0 = Overworld (0,0)
    private double pixelsPerSector = 5.0;
    private double panX = 0.0;
    private double panY = 0.0;
    private boolean centered = false;
    private boolean draggingMap = false;
    private double dragMovedDist = 0.0;

    private int infoScroll = 0;
    private int infoMaxScroll = 0;

    public LaunchPadScreen(LaunchPadMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 340;
        this.imageHeight = 256;
        this.inventoryLabelX = INV_X;
        this.inventoryLabelY = 156;
    }

    private PlanetConfig.Origin origin() {
        return PlanetConfig.Origin.of(minecraft.level.dimension().location());
    }

    @Override
    protected void init() {
        super.init();
        if (!centered) {
            // Open the map on the planet the player is scanning from
            centered = true;
            panX = -origin().gx() * pixelsPerSector;
            panY = -origin().gz() * pixelsPerSector;
        }
        int bx = leftPos + INFO_X;
        addRenderableWidget(new ModGuiUtils.TechButton(
                bx, topPos + 120, INFO_W, 16,
                Component.literal("Launch Scan (Radius)"),
                b -> PacketDistributor.sendToServer(new LaunchScanPayload(menu.getBlockPos(), 0, 0)),
                0xFF38BDF8
        ));

        addRenderableWidget(new ModGuiUtils.TechButton(
                bx, topPos + 138, 67, 16,
                Component.literal("Bind Card"),
                b -> PacketDistributor.sendToServer(new BindPlanetCardPayload(menu.getBlockPos(), selectedPlanetId, selectedPlanetId == 0L)),
                0xFF22C55E
        ));

        addRenderableWidget(new ModGuiUtils.TechButton(
                bx + 71, topPos + 138, 67, 16,
                Component.literal("Home Card"),
                b -> PacketDistributor.sendToServer(new BindPlanetCardPayload(menu.getBlockPos(), 0L, true)),
                0xFFA855F7
        ));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int mx = leftPos + MAP_X;
        int my = topPos + MAP_Y;
        if (mouseX >= mx && mouseX < mx + MAP_W && mouseY >= my && mouseY < my + MAP_H) {
            if (button == 0) {
                draggingMap = true;
                dragMovedDist = 0.0;
                return true;
            } else if (button == 1 || button == 2) {
                // Right/middle click resets view to Overworld
                panX = 0.0;
                panY = 0.0;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingMap && button == 0) {
            panX += dragX;
            panY += dragY;
            dragMovedDist += Math.hypot(dragX, dragY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingMap && button == 0) {
            draggingMap = false;
            if (dragMovedDist < 4.0) {
                selectPlanetAt(mouseX, mouseY);
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void selectPlanetAt(double mouseX, double mouseY) {
        int mx = leftPos + MAP_X;
        int my = topPos + MAP_Y;
        double cx = mx + MAP_W / 2.0 + panX;
        double cy = my + MAP_H / 2.0 + panY;

        double bestDist = 8.0;
        long bestId = selectedPlanetId;

        double owDist = Math.hypot(mouseX - cx, mouseY - cy);
        if (owDist <= bestDist) {
            bestDist = owDist;
            bestId = 0L;
        }

        for (long pid : ClientPlanetCache.getScannedPlanets().keySet()) {
            int gx = PlanetConfig.sectorXFromId(pid);
            int gz = PlanetConfig.sectorZFromId(pid);
            double px = cx + gx * pixelsPerSector;
            double py = cy + gz * pixelsPerSector;
            double d = Math.hypot(mouseX - px, mouseY - py);
            if (d <= bestDist) {
                bestDist = d;
                bestId = pid;
            }
        }

        if (bestId != selectedPlanetId) {
            selectedPlanetId = bestId;
            infoScroll = 0;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int mx = leftPos + MAP_X;
        int my = topPos + MAP_Y;
        if (mouseX >= mx && mouseX < mx + MAP_W && mouseY >= my && mouseY < my + MAP_H) {
            double factor = scrollY > 0 ? 1.25 : 0.8;
            pixelsPerSector = Math.max(1.5, Math.min(16.0, pixelsPerSector * factor));
            return true;
        }

        int ix = leftPos + INFO_X;
        int iy = topPos + INFO_Y;
        if (mouseX >= ix && mouseX < ix + INFO_W && mouseY >= iy && mouseY < iy + INFO_H) {
            infoScroll = Math.max(0, Math.min(infoMaxScroll, infoScroll - (int) (scrollY * 14)));
            return true;
        }

        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        ModGuiUtils.drawPanel(g, x, y, imageWidth, imageHeight, 0xFF38BDF8);

        // Pad FE Energy Bar
        ModGuiUtils.drawEnergyBar(g, x + BAR_X, y + BAR_Y, BAR_W, BAR_H,
                menu.getPadEnergy(), menu.getPadMaxEnergy(), 0xFF38BDF8, 0xFF0284C7);

        // 3 Machine Slot frames
        ModGuiUtils.drawSlotFrame(g, x + 24, y + 31);
        ModGuiUtils.drawSlotFrame(g, x + 24, y + 65);
        ModGuiUtils.drawSlotFrame(g, x + 24, y + 99);

        // Player inventory slot frames
        ModGuiUtils.drawPlayerInventorySlots(g, x + INV_X, y + INV_Y);

        // Star Map container
        int mx = x + MAP_X;
        int my = y + MAP_Y;
        ModGuiUtils.drawInsetBox(g, mx, my, MAP_W, MAP_H, 0xFF050811, 0xFF38BDF8);

        renderStarMap(g, mx, my);

        // Telemetry container
        ModGuiUtils.drawInsetBox(g, x + INFO_X, y + INFO_Y, INFO_W, INFO_H, ModGuiUtils.BG_INSET, 0xFF334155);
    }

    private void renderStarMap(GuiGraphics g, int mx, int my) {
        g.enableScissor(mx + 1, my + 1, mx + MAP_W - 1, my + MAP_H - 1);

        double cx = mx + MAP_W / 2.0 + panX;
        double cy = my + MAP_H / 2.0 + panY;

        // Subtle 5-sector grid lines
        int gridStep = 5;
        int minGx = (int) Math.floor((mx - cx) / pixelsPerSector / gridStep) * gridStep;
        int maxGx = (int) Math.ceil((mx + MAP_W - cx) / pixelsPerSector / gridStep) * gridStep;
        int minGz = (int) Math.floor((my - cy) / pixelsPerSector / gridStep) * gridStep;
        int maxGz = (int) Math.ceil((my + MAP_H - cy) / pixelsPerSector / gridStep) * gridStep;

        for (int gx = minGx; gx <= maxGx; gx += gridStep) {
            int lx = (int) Math.round(cx + gx * pixelsPerSector);
            g.fill(lx, my + 1, lx + 1, my + MAP_H - 1, gx == 0 ? 0x2838BDF8 : 0x14334155);
        }
        for (int gz = minGz; gz <= maxGz; gz += gridStep) {
            int ly = (int) Math.round(cy + gz * pixelsPerSector);
            g.fill(mx + 1, ly, mx + MAP_W - 1, ly + 1, gz == 0 ? 0x2838BDF8 : 0x14334155);
        }

        // Scan radius circle
        int availRange = menu.getAvailableRangeLy();
        if (availRange > 0) {
            double rPx = (availRange / 120.0) * pixelsPerSector;
            drawCircleOutline(g, cx + origin().gx() * pixelsPerSector, cy + origin().gz() * pixelsPerSector, rPx, 0x6638BDF8);
        }

        // Overworld (0, 0)
        int owx = (int) Math.round(cx);
        int owy = (int) Math.round(cy);
        g.fill(owx - 2, owy - 2, owx + 3, owy + 3, 0xFF22C55E);
        if (selectedPlanetId == 0L) {
            g.renderOutline(owx - 4, owy - 4, 9, 9, 0xFFFFFFFF);
        }

        // Discovered planets
        for (var entry : ClientPlanetCache.getScannedPlanets().entrySet()) {
            long pid = entry.getKey();
            int depth = entry.getValue();
            int gx = PlanetConfig.sectorXFromId(pid);
            int gz = PlanetConfig.sectorZFromId(pid);
            int px = (int) Math.round(cx + gx * pixelsPerSector);
            int py = (int) Math.round(cy + gz * pixelsPerSector);
            int color = depth > 0 ? 0xFFFACC15 : 0xFF38BDF8;
            g.fill(px - 2, py - 2, px + 3, py + 3, color);
            if (pid == selectedPlanetId) {
                g.renderOutline(px - 4, py - 4, 9, 9, 0xFFF43F5E);
            }
        }

        g.disableScissor();
    }

    private static void drawCircleOutline(GuiGraphics g, double cx, double cy, double radius, int color) {
        if (radius < 2.0) return;
        int segments = Math.max(32, Math.min(180, (int) (radius * 2.0)));
        for (int i = 0; i < segments; i++) {
            double angle = (2.0 * Math.PI * i) / segments;
            int px = (int) Math.round(cx + Math.cos(angle) * radius);
            int py = (int) Math.round(cy + Math.sin(angle) * radius);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, "Launch Pad", 8, 7, 0xE2E8F0, false);

        String stats = String.format("Range: %,d LY  |  Probe: %dm", menu.getAvailableRangeLy(), menu.getProbeDepth());
        g.drawString(this.font, stats, imageWidth - 8 - this.font.width(stats), 7, 0x94A3B8, false);

        // Machine slot labels
        g.drawString(this.font, "SAT", 25, 22, 0x94A3B8, false);
        g.drawString(this.font, "PRB", 25, 56, 0x94A3B8, false);
        g.drawString(this.font, "CRD", 25, 90, 0x94A3B8, false);

        // Player inventory label
        g.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0x94A3B8, false);

        // Scrollable telemetry panel
        renderTelemetry(g);
    }

    private void renderTelemetry(GuiGraphics g) {
        int tx = INFO_X + 5;
        int ty = INFO_Y + 4;
        int innerW = INFO_W - 14;

        List<ColoredLine> lines = buildTelemetryLines(innerW);
        int totalH = lines.size() * (this.font.lineHeight + 1);
        int visibleH = INFO_H - 8;
        infoMaxScroll = Math.max(0, totalH - visibleH);
        if (infoScroll > infoMaxScroll) infoScroll = infoMaxScroll;

        // Scissor uses screen coordinates, while renderLabels has pose translated to (leftPos, topPos)
        g.enableScissor(leftPos + INFO_X + 1, topPos + INFO_Y + 1, leftPos + INFO_X + INFO_W - 1, topPos + INFO_Y + INFO_H - 1);
        int drawY = ty - infoScroll;
        for (ColoredLine line : lines) {
            if (drawY + this.font.lineHeight >= INFO_Y && drawY <= INFO_Y + INFO_H) {
                g.drawString(this.font, line.text, tx, drawY, line.color, false);
            }
            drawY += this.font.lineHeight + 1;
        }
        g.disableScissor();

        ModGuiUtils.drawScrollbar(g, INFO_X + INFO_W - 5, INFO_Y + 3, INFO_H - 6, infoScroll, infoMaxScroll);
    }

    private List<ColoredLine> buildTelemetryLines(int wrapWidth) {
        List<ColoredLine> lines = new ArrayList<>();
        if (selectedPlanetId == 0L) {
            addWrapped(lines, "Overworld (0, 0)", wrapWidth, 0x22C55E);
            addWrapped(lines, "Home Planet", wrapWidth, 0xE2E8F0);
            addWrapped(lines, String.format("Warp Cost: %,d FE", PlanetConfig.homeWarpCost(origin())), wrapWidth, 0xC084FC);
            addWrapped(lines, "Atmosphere: Breathable (N2/O2)", wrapWidth, 0xA5F3FC);
            addWrapped(lines, "Temperature: 20C | Gravity: 1.00g", wrapWidth, 0x94A3B8);
            addWrapped(lines, "Click Launch Scan to sweep for planets within your Satellite range.", wrapWidth, 0x64748B);
            return lines;
        }

        PlanetConfig cfg = ClientPlanetCache.getConfig(selectedPlanetId);
        Integer depth = ClientPlanetCache.getProbeDepth(selectedPlanetId);
        addWrapped(lines, cfg.name(), wrapWidth, 0x38BDF8);
        addWrapped(lines, String.format("Tier %d | Sector (%d, %d) - %,d LY", cfg.tier(), cfg.gx(), cfg.gz(), cfg.distanceFrom(origin())), wrapWidth, 0x94A3B8);
        addWrapped(lines, cfg.archetype().displayName(), wrapWidth, 0xE2E8F0);
        addWrapped(lines, String.format("Size: %,dx%,d", cfg.sizeBlocks(), cfg.sizeBlocks()), wrapWidth, 0xCBD5E1);
        addWrapped(lines, String.format("Gravity: %.2fg | Temp: %dC", cfg.gravity(), cfg.temperatureC()), wrapWidth, 0xCBD5E1);
        addWrapped(lines, "Gas: " + cfg.archetype().gasComposition(), wrapWidth, 0xA5F3FC);
        if (cfg.isIrradiated()) {
            addWrapped(lines, "Hazard: High Radiation", wrapWidth, 0x4ADE80);
        }
        if (cfg.tier() == 3) {
            addWrapped(lines, "Gravity: Heavy (Stabilizer T1+)", wrapWidth, 0xFACC15);
        } else if (cfg.tier() == 4) {
            addWrapped(lines, "Gravity: Crushing (Stabilizer T2)", wrapWidth, 0xF87171);
        }
        addWrapped(lines, "Surface: " + cfg.surfaceBlock().getName().getString(), wrapWidth, 0xCBD5E1);

        if (depth == null || depth <= 0) {
            addWrapped(lines, "Ores: Insert a Probe Sonde & re-scan to reveal underground ores.", wrapWidth, 0xF87171);
        } else {
            addWrapped(lines, String.format("Probed: %dm (%.1fx ore density)", depth, cfg.oreMultiplier()), wrapWidth, 0xFACC15);
            String allOres = cfg.primaryOres().stream()
                    .map(b -> b.getName().getString().replace("Deepslate ", "").replace(" Ore", ""))
                    .collect(Collectors.joining(", "));
            addWrapped(lines, "Ores: " + allOres, wrapWidth, 0x86EFAC);
        }
        addWrapped(lines, String.format("Warp Cost: %,d FE", cfg.warpEnergyCost(origin())), wrapWidth, 0xC084FC);
        return lines;
    }

    private void addWrapped(List<ColoredLine> out, String text, int width, int color) {
        for (FormattedCharSequence seq : this.font.split(Component.literal(text), width)) {
            out.add(new ColoredLine(seq, color));
        }
    }

    private record ColoredLine(FormattedCharSequence text, int color) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderCustomTooltips(g, mouseX, mouseY);
        renderTooltip(g, mouseX, mouseY);
    }

    private void renderCustomTooltips(GuiGraphics g, int mouseX, int mouseY) {
        // Energy bar tooltip
        int bx = leftPos + BAR_X;
        int by = topPos + BAR_Y;
        if (mouseX >= bx && mouseX < bx + BAR_W && mouseY >= by && mouseY < by + BAR_H) {
            List<Component> tip = List.of(
                    Component.literal(String.format("Pad Energy: %,d / %,d FE", menu.getPadEnergy(), menu.getPadMaxEnergy())),
                    Component.literal(String.format("Satellite: %,d / %,d FE", menu.getSatEnergy(), menu.getSatMaxEnergy()))
            );
            g.renderComponentTooltip(this.font, tip, mouseX, mouseY);
            return;
        }

        // Empty machine slot tooltips
        if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < 3) {
            String hint = switch (hoveredSlot.index) {
                case LaunchPadBlockEntity.SLOT_SATELLITE -> "Scanner Satellite (T1-T4)";
                case LaunchPadBlockEntity.SLOT_PROBE -> "Probe Sonde (reveals ores)";
                case LaunchPadBlockEntity.SLOT_CARD -> "Planet Data Card";
                default -> "";
            };
            if (!hint.isEmpty()) {
                g.renderTooltip(this.font, Component.literal(hint), mouseX, mouseY);
                return;
            }
        }

        // Star Map hover tooltip
        int mx = leftPos + MAP_X;
        int my = topPos + MAP_Y;
        if (mouseX >= mx && mouseX < mx + MAP_W && mouseY >= my && mouseY < my + MAP_H) {
            double cx = mx + MAP_W / 2.0 + panX;
            double cy = my + MAP_H / 2.0 + panY;
            for (long pid : ClientPlanetCache.getScannedPlanets().keySet()) {
                int gx = PlanetConfig.sectorXFromId(pid);
                int gz = PlanetConfig.sectorZFromId(pid);
                double px = cx + gx * pixelsPerSector;
                double py = cy + gz * pixelsPerSector;
                if (Math.hypot(mouseX - px, mouseY - py) <= 5.0) {
                    PlanetConfig cfg = ClientPlanetCache.getConfig(pid);
                    g.renderComponentTooltip(this.font, List.of(
                            Component.literal(cfg.name()),
                            Component.literal(String.format("%s - %,d LY", cfg.archetype().displayName(), cfg.distanceFrom(origin())))
                    ), mouseX, mouseY);
                    return;
                }
            }
        }
    }
}
