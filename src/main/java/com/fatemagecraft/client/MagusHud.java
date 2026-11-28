package com.fatemagecraft.client;

import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Compact top-left panel:
 * <pre>
 *  ◆ CIRCUITS ON   [heat bar]
 *  Od    ██████████░░  412/550
 *  Mana  ███░░░░░░░░░  Leyline 28%
 *  Aria  ■■■□□□□□□□    3/10      (idle: "Gandr · Single-Line")
 * </pre>
 */
public final class MagusHud {
    private MagusHud() {}

    private static final int X = 6, Y = 6, BAR_W = 82, BAR_H = 5, LABEL_W = 30, ROW = 11;

    private static final int PANEL_BG = 0x90101018;
    private static final int TRACK = 0xFF2A2A33;
    private static final int OD_COLOR = 0xFF3FD8C4;
    private static final int OD_LOW = 0xFFD84A3F;
    private static final int MANA_COLOR = 0xFF7FD45A;
    private static final int MANA_SEPIA = 0xFF8C7A5A;
    private static final int ARIA_COLOR = 0xFFE7C15C;
    private static final int TEXT = 0xFFE6E6EE;
    private static final int TEXT_DIM = 0xFF8A8A99;

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return;
        MagusData d = ModAttachments.get(mc.player);
        if (!d.isAwakened()) return;

        Font font = mc.font;
        boolean chanting = d.isChanting();
        int rows = 4;
        int panelW = LABEL_W + BAR_W + 72;
        g.fill(X - 3, Y - 3, X + panelW, Y + rows * ROW, PANEL_BG);

        int y = Y;
        circuitRow(g, font, d, y);
        y += ROW;

        float odFrac = d.odFraction();
        label(g, font, "Od", y);
        bar(g, y, odFrac, odFrac < MagusBalance.EXHAUSTION_THRESHOLD ? OD_LOW : OD_COLOR);
        g.text(font, "%d/%d".formatted(Mth.floor(d.od()), Mth.floor(d.odMax())), X + LABEL_W + BAR_W + 4, y, TEXT_DIM, false);
        y += ROW;

        label(g, font, "Mana", y);
        int manaColor = d.ambientMana() < 0.2f ? MANA_SEPIA : MANA_COLOR;
        bar(g, y, d.ambientMana(), manaColor);
        // Held Mana overlaid as a thin line under the density bar.
        float held = d.manaCapacity() > 0 ? d.mana() / d.manaCapacity() : 0;
        if (held > 0) g.fill(X + LABEL_W, y + BAR_H + 1, X + LABEL_W + Math.round(BAR_W * held), y + BAR_H + 2, 0xFFB8F59A);
        g.text(font, "%d%%".formatted(Math.round(d.ambientMana() * 100)), X + LABEL_W + BAR_W + 4, y, TEXT_DIM, false);
        y += ROW;

        if (chanting) ariaRow(g, font, d, y);
        else selectionRow(g, font, d, y);
    }

    /** Idle: which craft the chant key will sing, and at what length. */
    private static void selectionRow(GuiGraphicsExtractor g, Font font, MagusData d, int y) {
        label(g, font, "Aria", y);
        Magecraft craft = AriaChant.selected(d);
        Component text = craft == null
                ? Component.translatable("hud.fatemagecraft.no_chant")
                : Component.translatable("hud.fatemagecraft.selection", craft.displayName(),
                        Component.translatable(d.selectedAria().translationKey()));
        g.text(font, text, X + LABEL_W, y - 1, TEXT_DIM, false);
    }

    private static void circuitRow(GuiGraphicsExtractor g, Font font, MagusData d, int y) {
        boolean on = d.circuitsActive();
        long t = System.currentTimeMillis();
        int pip = on ? (d.isOverheating() && (t / 150) % 2 == 0 ? 0xFFFF5030 : 0xFF40F0A0) : 0xFF55555F;
        g.fill(X, y + 1, X + 5, y + 6, pip);
        Component status = Component.translatable(on ? "hud.fatemagecraft.circuits_on" : "hud.fatemagecraft.circuits_off");
        g.text(font, status, X + 8, y, on ? TEXT : TEXT_DIM, false);
        // Stats follow the status text so a long translation never overlaps them.
        int statsX = Math.max(X + LABEL_W + BAR_W + 4, X + 8 + font.width(status) + 6);
        g.text(font, "×%d Q%.2f".formatted(d.circuitQuantity(), d.circuitQuality()), statsX, y, TEXT_DIM, false);

        // Heat: a thin strip under the status line, aligned with the bars below.
        float heat = d.circuitHeat() / MagusBalance.HEAT_BACKLASH;
        if (heat > 0.01f) {
            int hx = X + LABEL_W;
            int heatColor = heat < 0.4f ? 0xFFE0C040 : heat < MagusBalance.HEAT_OVERHEAT / MagusBalance.HEAT_BACKLASH ? 0xFFF08030 : 0xFFFF3020;
            g.fill(hx, y + 9, hx + BAR_W, y + 10, TRACK);
            g.fill(hx, y + 9, hx + Math.round(BAR_W * Mth.clamp(heat, 0, 1)), y + 10, heatColor);
        }
    }

    private static void ariaRow(GuiGraphicsExtractor g, Font font, MagusData d, int y) {
        label(g, font, "Aria", y);
        int count = Math.max(1, d.ariaRequired());
        int gap = 1;
        int seg = Math.max(2, (BAR_W - gap * (count - 1)) / count);
        for (int i = 0; i < count; i++) {
            int sx = X + LABEL_W + i * (seg + gap);
            g.fill(sx, y, sx + seg, y + BAR_H, i < d.ariaProgress() ? ARIA_COLOR : TRACK);
        }
        g.text(font, "%d/%d".formatted(d.ariaProgress(), count), X + LABEL_W + BAR_W + 4, y, ARIA_COLOR, false);
    }

    private static void label(GuiGraphicsExtractor g, Font font, String text, int y) {
        g.text(font, text, X, y - 1, TEXT, false);
    }

    private static void bar(GuiGraphicsExtractor g, int y, float frac, int color) {
        int x0 = X + LABEL_W;
        g.fill(x0, y, x0 + BAR_W, y + BAR_H, TRACK);
        g.fill(x0, y, x0 + Math.round(BAR_W * Mth.clamp(frac, 0, 1)), y + BAR_H, color);
    }
}
