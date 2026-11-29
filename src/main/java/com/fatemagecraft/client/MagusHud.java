package com.fatemagecraft.client;

import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Compact top-left panel:
 * <pre>
 *  ◆ CIRCUITS ON   ×27 Q1.20
 *  Od    ██████████░░  412/550
 *  Mana  ███░░░░░░░░░  Leyline 28%
 *  Aria  Gandr         3/10      (idle: "Gandr · Single-Line")
 *        “The formula turns; the world listens.”
 * </pre>
 * Circuit heat is not a bar: it shows on the arm itself ({@code CircuitArmGlow}).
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
        var eyes = mc.player.getData(ModAttachments.EYES);
        boolean wearsEye = eyes.eye().getItem() instanceof com.fatemagecraft.eye.MysticEyeItem;
        int rows = (chanting ? 5 : 4) + (wearsEye ? 1 : 0);
        int panelW = LABEL_W + BAR_W + 72;
        if (chanting) panelW = Math.max(panelW, LABEL_W + font.width(verse(d)) + 6);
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
        y += chanting ? 2 * ROW : ROW;
        if (wearsEye) eyeRow(g, font, eyes, y, mc.level == null ? 0 : mc.level.getGameTime());
    }

    /** Mystic Eyes: which eye, lit in its rank's colour while open. */
    private static void eyeRow(GuiGraphicsExtractor g, Font font, com.fatemagecraft.eye.EyeState eyes, int y, long time) {
        var type = ((com.fatemagecraft.eye.MysticEyeItem) eyes.eye().getItem()).type();
        label(g, font, "Eyes", y);
        int color = 0xFF000000 | type.rank().color(time);
        g.fill(X + LABEL_W, y + 1, X + LABEL_W + 5, y + 6, eyes.active() ? color : 0xFF55555F);
        g.text(font, Component.translatable(type.translationKey()), X + LABEL_W + 8, y - 1, eyes.active() ? color : TEXT_DIM, false);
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
        // Heat shows on the circuits themselves (CircuitArmGlow); the pip above flashes when overheating.
    }

    /** The verse just sung; empty until the first segment completes. */
    private static Component verse(MagusData d) {
        if (d.ariaProgress() == 0) return Component.literal("…");
        return Component.translatable("aria.fatemagecraft.verse." + ((d.ariaProgress() - 1) % AriaChant.VERSES))
                .withStyle(ChatFormatting.ITALIC);
    }

    /** Chanting: the craft and count on one row, the verse being sung on the next. */
    private static void ariaRow(GuiGraphicsExtractor g, Font font, MagusData d, int y) {
        label(g, font, "Aria", y);
        Magecraft craft = d.chantCraft().map(ModMagecraft::get).orElse(null);
        if (craft != null) g.text(font, craft.displayName(), X + LABEL_W, y - 1, TEXT_DIM, false);
        g.text(font, "%d/%d".formatted(d.ariaProgress(), Math.max(1, d.ariaRequired())), X + LABEL_W + BAR_W + 4, y - 1, ARIA_COLOR, false);
        g.text(font, verse(d), X + LABEL_W, y + ROW - 1, ARIA_COLOR, false);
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
