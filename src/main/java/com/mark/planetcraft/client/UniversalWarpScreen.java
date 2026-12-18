package com.mark.planetcraft.client;

import com.mark.planetcraft.menu.UniversalWarpMenu;
import com.mark.planetcraft.network.UniversalWarpPayload;
import com.mark.planetcraft.planet.PlanetConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Destination selector screen for the Universal Warp Pad.
 */
public class UniversalWarpScreen extends AbstractContainerScreen<UniversalWarpMenu> {
    private static final int BAR_X = 8;
    private static final int BAR_Y = 26;
    private static final int BAR_W = 10;
    private static final int BAR_H = 186;

    private static final int LIST_X = 24;
    private static final int LIST_Y = 48;
    private static final int LIST_W = 248;
    private static final int LIST_H = 164;
    private static final int ROW_H = 26;

    private int scrollOffset = 0;
    private int maxScroll = 0;
    private final List<PlanetConfig> planets = new ArrayList<>();

    public UniversalWarpScreen(UniversalWarpMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 280;
        this.imageHeight = 220;
    }

    private PlanetConfig.Origin origin() {
        return PlanetConfig.Origin.of(minecraft.level.dimension().location());
    }

    @Override
    protected void init() {
        super.init();
        planets.clear();
        for (long pid : ClientPlanetCache.getScannedPlanets().keySet()) {
            planets.add(ClientPlanetCache.getConfig(pid));
        }
        PlanetConfig.Origin origin = origin();
        planets.sort(Comparator.comparingInt((PlanetConfig c) -> c.distanceFrom(origin)));

        addRenderableWidget(new ModGuiUtils.TechButton(
                leftPos + LIST_X, topPos + 26, LIST_W, 18,
                Component.literal(String.format("Warp to Overworld (Home)  -  %,d FE", PlanetConfig.homeWarpCost(origin))),
                b -> PacketDistributor.sendToServer(new UniversalWarpPayload(menu.getBlockPos(), 0L, true)),
                0xFF22C55E
        ));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int lx = leftPos + LIST_X;
        int ly = topPos + LIST_Y;
        if (mouseX >= lx && mouseX < lx + LIST_W && mouseY >= ly && mouseY < ly + LIST_H) {
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (int) (scrollY * 18)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int lx = leftPos + LIST_X + 2;
            int ly = topPos + LIST_Y + 2;
            int lw = LIST_W - 10;
            if (mouseX >= lx && mouseX < lx + lw && mouseY >= ly && mouseY < topPos + LIST_Y + LIST_H - 2) {
                int relY = (int) (mouseY - ly) + scrollOffset;
                int idx = relY / ROW_H;
                if (idx >= 0 && idx < planets.size()) {
                    PlanetConfig cfg = planets.get(idx);
                    PacketDistributor.sendToServer(new UniversalWarpPayload(menu.getBlockPos(), cfg.planetId(), false));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        ModGuiUtils.drawPanel(g, x, y, imageWidth, imageHeight, 0xFFA855F7);

        ModGuiUtils.drawEnergyBar(g, x + BAR_X, y + BAR_Y, BAR_W, BAR_H,
                menu.getEnergy(), menu.getMaxEnergy(), 0xFFC084FC, 0xFF7E22CE);

        ModGuiUtils.drawInsetBox(g, x + LIST_X, y + LIST_Y, LIST_W, LIST_H, ModGuiUtils.BG_INSET, 0xFF334155);

        renderPlanetList(g, x, y, mouseX, mouseY);
    }

    private void renderPlanetList(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
        int lx = x + LIST_X;
        int ly = y + LIST_Y;
        int totalH = planets.size() * ROW_H;
        int visibleH = LIST_H - 4;
        maxScroll = Math.max(0, totalH - visibleH);
        if (scrollOffset > maxScroll) scrollOffset = maxScroll;

        g.enableScissor(lx + 1, ly + 1, lx + LIST_W - 1, ly + LIST_H - 1);

        if (planets.isEmpty()) {
            String empty = "No planets scanned yet. Use a Launch Pad!";
            g.drawString(this.font, empty, lx + (LIST_W - this.font.width(empty)) / 2, ly + 74, 0x64748B, false);
        } else {
            int rowW = LIST_W - 10;
            for (int i = 0; i < planets.size(); i++) {
                int ry = ly + 2 + i * ROW_H - scrollOffset;
                if (ry + ROW_H < ly || ry > ly + LIST_H) continue;

                PlanetConfig cfg = planets.get(i);
                boolean hovered = mouseX >= lx + 2 && mouseX < lx + 2 + rowW
                        && mouseY >= Math.max(ly + 1, ry) && mouseY < Math.min(ly + LIST_H - 1, ry + ROW_H - 2);

                int bg = hovered ? 0xFF222B3E : 0xFF151C2A;
                int border = hovered ? 0xFFA855F7 : 0xFF283244;
                ModGuiUtils.drawInsetBox(g, lx + 2, ry, rowW, ROW_H - 2, bg, border);

                g.drawString(this.font, cfg.name(), lx + 7, ry + 3, 0x38BDF8, false);
                String arch = "T" + cfg.tier() + " " + cfg.archetype().displayName();
                g.drawString(this.font, arch, lx + rowW - 3 - this.font.width(arch), ry + 3, 0xCBD5E1, false);

                String radTag = cfg.isIrradiated() ? " | RAD" : "";
                String meta = String.format("%,d LY  |  %,dx%,d  |  %dC%s", cfg.distanceFrom(origin()), cfg.sizeBlocks(), cfg.sizeBlocks(), cfg.temperatureC(), radTag);
                g.drawString(this.font, meta, lx + 7, ry + 13, 0x94A3B8, false);

                int cost = cfg.warpEnergyCost(origin());
                boolean canAfford = menu.getEnergy() >= cost;
                String costStr = String.format("%,d FE", cost);
                g.drawString(this.font, costStr, lx + rowW - 3 - this.font.width(costStr), ry + 13, canAfford ? 0x86EFAC : 0xF87171, false);
            }
        }

        g.disableScissor();

        ModGuiUtils.drawScrollbar(g, lx + LIST_W - 5, ly + 3, LIST_H - 6, scrollOffset, maxScroll);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, "Universal Warp Pad", 8, 7, 0xE9D5FF, false);
        String fe = String.format("%,d FE", menu.getEnergy());
        g.drawString(this.font, fe, imageWidth - 8 - this.font.width(fe), 7, 0xC084FC, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int bx = leftPos + BAR_X;
        int by = topPos + BAR_Y;
        if (mouseX >= bx && mouseX < bx + BAR_W && mouseY >= by && mouseY < by + BAR_H) {
            g.renderTooltip(this.font, Component.literal(String.format("Energy: %,d / %,d FE", menu.getEnergy(), menu.getMaxEnergy())), mouseX, mouseY);
        }
    }
}
