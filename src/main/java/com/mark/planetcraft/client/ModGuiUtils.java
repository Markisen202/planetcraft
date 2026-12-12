package com.mark.planetcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Shared sci-fi / tech GUI rendering helpers for PlanetCraft screens.
 */
public final class ModGuiUtils {
    public static final int BG_MAIN = 0xFF141822;
    public static final int BG_HEADER = 0xFF1B2232;
    public static final int BG_INSET = 0xFF0B0E16;
    public static final int BORDER_OUTER = 0xFF090B10;
    public static final int BORDER_LIGHT = 0xFF334155;
    public static final int SLOT_BG = 0xFF0D111A;
    public static final int SLOT_SHADOW = 0xFF06080D;
    public static final int SLOT_HIGHLIGHT = 0xFF283244;

    private ModGuiUtils() {
    }

    public static void drawPanel(GuiGraphics g, int x, int y, int w, int h, int accentColor) {
        // Outer dark border
        g.fill(x, y, x + w, y + h, BORDER_OUTER);
        // Main body
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, BG_MAIN);
        // Header strip
        g.fill(x + 1, y + 1, x + w - 1, y + 20, BG_HEADER);
        // Subtle 1px inner bevel
        g.fill(x + 1, y + 1, x + w - 1, y + 2, BORDER_LIGHT);
        g.fill(x + 1, y + 1, x + 2, y + h - 1, BORDER_LIGHT);
        // Accent line under header
        g.fill(x + 1, y + 20, x + w - 1, y + 21, accentColor);
    }

    public static void drawInsetBox(GuiGraphics g, int x, int y, int w, int h, int bgColor, int borderColor) {
        g.fill(x, y, x + w, y + h, borderColor);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, bgColor);
    }

    public static void drawSlotFrame(GuiGraphics g, int slotX, int slotY) {
        // slotX, slotY are the top-left of the 18x18 slot (Item is at slotX+1, slotY+1)
        g.fill(slotX, slotY, slotX + 18, slotY + 18, SLOT_BG);
        // Top & left shadow
        g.fill(slotX, slotY, slotX + 18, slotY + 1, SLOT_SHADOW);
        g.fill(slotX, slotY, slotX + 1, slotY + 18, SLOT_SHADOW);
        // Bottom & right highlight
        g.fill(slotX, slotY + 17, slotX + 18, slotY + 18, SLOT_HIGHLIGHT);
        g.fill(slotX + 17, slotY, slotX + 18, slotY + 18, SLOT_HIGHLIGHT);
    }

    public static void drawPlayerInventorySlots(GuiGraphics g, int invX, int invY) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                drawSlotFrame(g, invX - 1 + col * 18, invY - 1 + row * 18);
            }
        }
        for (int col = 0; col < 9; col++) {
            drawSlotFrame(g, invX - 1 + col * 18, invY - 1 + 58);
        }
    }

    public static void drawEnergyBar(GuiGraphics g, int x, int y, int w, int h, int energy, int maxEnergy, int colorTop, int colorBottom) {
        drawInsetBox(g, x, y, w, h, 0xFF080A10, 0xFF283244);
        if (maxEnergy <= 0 || energy <= 0) return;
        double ratio = Math.min(1.0, Math.max(0.0, (double) energy / (double) maxEnergy));
        int fillH = Math.max(1, (int) Math.round((h - 2) * ratio));
        int top = y + h - 1 - fillH;
        g.fillGradient(x + 1, top, x + w - 1, y + h - 1, colorTop, colorBottom);
    }

    public static void drawScrollbar(GuiGraphics g, int x, int y, int h, int scrollOffset, int maxScroll) {
        if (maxScroll <= 0) return;
        g.fill(x, y, x + 3, y + h, 0xFF0A0D14);
        int thumbH = Math.max(12, h / (maxScroll / 20 + 2));
        int thumbY = y + (int) Math.round(((double) scrollOffset / (double) maxScroll) * (h - thumbH));
        g.fill(x, thumbY, x + 3, thumbY + thumbH, 0xFF38BDF8);
    }

    /**
     * Sleek flat-tech button that matches the dark slate UI without clipping text.
     */
    public static class TechButton extends Button {
        private final int accentColor;

        public TechButton(int x, int y, int width, int height, Component message, OnPress onPress, int accentColor) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
            this.accentColor = accentColor;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int bg = !this.active ? 0xFF11151E : (this.isHoveredOrFocused() ? 0xFF222B3E : 0xFF1A2232);
            int border = !this.active ? 0xFF1E2634 : (this.isHoveredOrFocused() ? accentColor : 0xFF3B4A66);
            int textCol = !this.active ? 0xFF64748B : (this.isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFE2E8F0);

            g.fill(getX(), getY(), getX() + width, getY() + height, border);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, bg);
            // Subtle top highlight
            if (this.active) {
                g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + 2, 0x22FFFFFF);
            }

            Font font = Minecraft.getInstance().font;
            int textW = font.width(getMessage());
            int tx = getX() + (width - textW) / 2;
            int ty = getY() + (height - font.lineHeight) / 2 + 1;
            g.drawString(font, getMessage(), tx, ty, textCol, false);
        }
    }
}
