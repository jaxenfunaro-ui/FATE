package com.fatemagecraft.client;

import com.fatemagecraft.magecraft.AriaChant;
import com.fatemagecraft.magecraft.Magecraft;
import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.circuit.CircuitController;
import com.fatemagecraft.registry.ModAttachments;
import com.fatemagecraft.registry.ModMagecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/**
 * Magus HUD, drawn like ufotable's on-screen magecraft rather than a stat panel:
 * <ul>
 *   <li>top left, no box: the Magic Circuits as a lit trace with one node per circuit,
 *       then slanted Od and Mana gauges on a gold rule;</li>
 *   <li>while chanting, the verse runs as a letterboxed subtitle above the hotbar,
 *       with a diamond per verse in the aria.</li>
 * </ul>
 * Circuit heat shows on the arm ({@code CircuitArmGlow}) and in the trace's colour.
 * Everything dims while nothing is happening; spent Od leaves a pale trail that drains after a beat.
 */
public final class MagusHud {
    private MagusHud() {}

    private static final int X = 8, Y = 8, W = 104;

    private static final int GOLD = 0xFFD9B45A;
    private static final int GOLD_DIM = 0xFF6E5A2E;
    private static final int BACK = 0xA0000000;
    private static final int OD_COLOR = 0xFF3FD8C4;
    private static final int OD_LOW = 0xFFD84A3F;
    private static final int OD_TRAIL = 0xFFE8F4F0;
    private static final int MANA_COLOR = 0xFF7FD45A;
    private static final int MANA_SEPIA = 0xFF8C7A5A;
    private static final int DEAD = 0xFF3A3A44;
    private static final int TEXT = 0xFFF2EEE4;
    private static final int TEXT_DIM = 0xFF9A968C;

    /** Seconds of calm before the HUD dims, and how far it dims. */
    private static final float IDLE_SECS = 4, IDLE_ALPHA = 0.35f;

    // Client-only animation state; one local player.
    private static long lastNanos;
    private static float alpha = 1, idleFor, odShown = -1, odTrail, trailHold, manaShown = -1;
    private static float lastOd = -1;
    /** Multiplier applied to every colour drawn this frame. */
    private static float fade = 1;

    /** Advances the fade and bar animations; called once per frame. */
    private static void animate(MagusData d) {
        long now = System.nanoTime();
        float dt = lastNanos == 0 ? 0 : Math.min((now - lastNanos) / 1e9f, 0.25f);
        lastNanos = now;

        float od = d.odFraction();
        boolean busy = d.circuitsActive() || d.isChanting() || od < 0.999f || d.mana() > 0
                || (lastOd >= 0 && Math.abs(od - lastOd) > 1e-4f);
        idleFor = busy ? 0 : idleFor + dt;
        float target = idleFor > IDLE_SECS ? IDLE_ALPHA : 1;
        alpha += (target - alpha) * Math.min(1, dt * (target > alpha ? 12 : 2));

        if (odShown < 0) odShown = odTrail = od;
        if (od < odShown - 0.002f) trailHold = 0.6f;           // a fresh spend: hold the trail a beat
        odShown += (od - odShown) * Math.min(1, dt * 14);
        if (od > odTrail) odTrail = od;                         // regen never leaves a trail
        else if ((trailHold -= dt) <= 0) odTrail = Math.max(od, odTrail - dt * 0.6f);
        lastOd = od;

        float mana = d.ambientMana();
        manaShown = manaShown < 0 ? mana : manaShown + (mana - manaShown) * Math.min(1, dt * 6);
    }

    /** {@code color} with its alpha scaled by this frame's fade. */
    private static int f(int color) {
        return ARGB.color(Math.round(ARGB.alpha(color) * fade), color);
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.isSpectator()) return;
        MagusData d = ModAttachments.get(mc.player);
        if (!d.isAwakened()) return;

        animate(d);
        fade = alpha;
        Font font = mc.font;
        float t = System.currentTimeMillis() % 1_000_000L / 1000f;   // keep it small: a float of epoch millis steps every ~131 s

        int y = Y;
        circuits(g, font, d, y, t);
        y += 14;

        float odFrac = d.odFraction();
        boolean low = odFrac < MagusBalance.EXHAUSTION_THRESHOLD;
        // Exhausted Od pulses so it is noticed without reading the number.
        int odColor = low ? ARGB.srgbLerp(0.5f + 0.5f * Mth.sin(t * 6), OD_LOW, 0xFF5A1A14) : OD_COLOR;
        gauge(g, y, 6, new float[] {odTrail, odShown}, new int[] {OD_TRAIL, odColor});
        small(g, font, Component.literal("OD"), X + W + 5, y, GOLD);
        small(g, font, Component.literal("%d/%d".formatted(Mth.floor(d.od()), Mth.floor(d.odMax()))),
                X + W + 18, y, low ? OD_LOW : TEXT);
        y += 10;

        float held = d.manaCapacity() > 0 ? d.mana() / d.manaCapacity() : 0;
        int manaColor = d.ambientMana() < 0.2f ? MANA_SEPIA : MANA_COLOR;
        gauge(g, y, 3, new float[] {manaShown}, new int[] {manaColor});
        // Held Mana rides the gold rule under the density gauge.
        if (held > 0) g.fill(X, y + 3, X + Math.round(W * held), y + 4, f(0xFFB8F59A));
        small(g, font, Component.literal("MANA %d%%".formatted(Math.round(d.ambientMana() * 100))), X + W + 5, y - 1, TEXT_DIM);
        y += 9;

        // A vampire's blood: what is left before the body starts to break down.
        var vampire = mc.player.getData(ModAttachments.VAMPIRE);
        if (vampire.rank() > 0) {
            float blood = vampire.blood() / com.fatemagecraft.vampire.Vampirism.MAX_BLOOD;
            int bloodColor = blood < 0.15f ? ARGB.srgbLerp(0.5f + 0.5f * Mth.sin(t * 6), 0xFFE0304A, 0xFF3A0A10) : 0xFF8A0F1E;
            gauge(g, y, 3, new float[] {blood}, new int[] {bloodColor});
            small(g, font, Component.translatable("hud.fatemagecraft.blood", com.fatemagecraft.vampire.Vampirism.rankName(vampire.rank())),
                    X + W + 5, y - 1, 0xFFC8404A);
            y += 9;
        }

        if (!d.isChanting()) {
            Magecraft craft = AriaChant.selected(d);
            Component text = craft == null
                    ? Component.translatable("hud.fatemagecraft.no_chant")
                    : Component.translatable("hud.fatemagecraft.selection", craft.displayName(),
                            Component.translatable(d.selectedAria().translationKey()));
            small(g, font, Component.literal("◆ ").append(text), X, y, TEXT_DIM);
            y += 8;
        } else {
            chant(g, font, d);
        }

        var eyes = mc.player.getData(ModAttachments.EYES);
        if (eyes.eye().getItem() instanceof com.fatemagecraft.eye.MysticEyeItem eye) {
            int color = eyes.active() ? 0xFF000000 | eye.type().rank().color(mc.level == null ? 0 : mc.level.getGameTime()) : TEXT_DIM;
            small(g, font, Component.literal("◉ ").append(Component.translatable(eye.type().translationKey())), X, y, color);
        }
    }

    /**
     * The Magic Circuits as a trace: one node per circuit along a line, lit in the circuits'
     * colour (teal → amber → red with heat) and shimmering while open, dead grey while closed.
     */
    private static void circuits(GuiGraphicsExtractor g, Font font, MagusData d, int y, float t) {
        boolean on = d.circuitsActive();
        int color = 0xFF000000 | CircuitController.circuitColor(d);
        int n = Math.max(1, d.circuitQuantity());
        float step = (float) W / n;
        int mid = y + 4;
        g.fill(X, mid, X + W, mid + 1, f(on ? ARGB.scaleRGB(color, 0.55f) : DEAD));
        if (on) g.fill(X, mid - 1, X + W, mid + 2, f(ARGB.color(40, color)));          // soft bloom
        for (int i = 0; i < n; i++) {
            int x = X + (int) (i * step + step / 2);
            int h = on ? 1 + (i * 7 % 3) : i * 7 % 3 == 0 ? 1 : 0;                                                    // uneven, like real nerves
            int c = DEAD;
            if (on) {
                float shimmer = 0.6f + 0.4f * Mth.sin(t * 5 + i * 1.7f);
                if (d.isOverheating()) shimmer *= 0.5f + 0.5f * Math.abs(Mth.sin(t * 17 + i));
                c = ARGB.srgbLerp(shimmer * 0.4f, ARGB.scaleRGB(color, 0.5f + 0.5f * shimmer), 0xFFFFFFFF);
            }
            g.fill(x, mid - h, x + 1, mid + 1 + h, f(c));
        }
        Component status = Component.translatable(on ? "hud.fatemagecraft.circuits_on" : "hud.fatemagecraft.circuits_off");
        small(g, font, status, X + W + 5, y - 1, on ? color : TEXT_DIM);
        small(g, font, Component.literal("×%d  Q%.2f".formatted(d.circuitQuantity(), d.circuitQuality())), X + W + 5, y + 6, TEXT_DIM);
    }

    /** A slanted gauge on a gold rule; layers draw back to front. */
    private static void gauge(GuiGraphicsExtractor g, int y, int h, float[] fracs, int[] colors) {
        slant(g, y, h, 1, BACK);
        for (int i = 0; i < fracs.length; i++) slant(g, y, h, fracs[i], colors[i]);
        g.fill(X - 2, y + h, X + W + 2, y + h + 1, f(GOLD_DIM));
        g.fill(X - 2, y + h, X + 14, y + h + 1, f(GOLD));                                  // bright gold head
    }

    /** Rows shifted one pixel each so the gauge leans forward like a blade. */
    private static void slant(GuiGraphicsExtractor g, int y, int h, float frac, int color) {
        int w = Math.round(W * Mth.clamp(frac, 0, 1));
        if (w <= 0) return;
        for (int r = 0; r < h; r++) {
            int shift = h - 1 - r;
            int c = r == 0 && color != BACK ? ARGB.srgbLerp(0.35f, color, 0xFFFFFFFF) : color;
            g.fill(X + shift, y + r, X + Math.min(W, w + shift), y + r + 1, f(c));
        }
    }

    /**
     * The aria as a letterboxed subtitle above the hotbar: craft name in small gold, the verse
     * just sung in italics, and a diamond for each verse, filled as it is sung.
     */
    private static void chant(GuiGraphicsExtractor g, Font font, MagusData d) {
        int cx = g.guiWidth() / 2, y = g.guiHeight() - 118;  // clear of the action-bar line
        Component verse = verse(d);
        int half = Math.max(80, font.width(verse) / 2 + 30);
        // Band fades out at both ends; gold hairlines frame it.
        int slices = 24;
        for (int i = 0; i < slices; i++) {
            float edge = 1 - Math.abs((i + 0.5f) / slices * 2 - 1);
            int x0 = cx - half + i * 2 * half / slices, x1 = cx - half + (i + 1) * 2 * half / slices;
            float a = Math.min(1, edge * 2.5f);
            g.fill(x0, y, x1, y + 26, f(ARGB.color(Math.round(150 * a), 0)));
            g.fill(x0, y, x1, y + 1, f(ARGB.color(Math.round(200 * a), GOLD)));
            g.fill(x0, y + 25, x1, y + 26, f(ARGB.color(Math.round(200 * a), GOLD)));
        }
        Magecraft craft = d.chantCraft().map(ModMagecraft::get).orElse(null);
        if (craft != null) {
            Component name = craft.displayName().copy().withStyle(ChatFormatting.BOLD);
            small(g, font, name, cx - Math.round(font.width(name) * 0.75f / 2), y - 8, GOLD);
        }
        g.text(font, verse, cx - font.width(verse) / 2, y + 5, f(TEXT), true);
        int req = Math.max(1, d.ariaRequired());
        int x0 = cx - (req * 7 - 2) / 2;
        for (int i = 0; i < req; i++) diamond(g, x0 + i * 7 + 2, y + 19, i < d.ariaProgress() ? GOLD : GOLD_DIM);
    }

    /** A 5-pixel diamond centred on (x, y). */
    private static void diamond(GuiGraphicsExtractor g, int x, int y, int color) {
        for (int r = -2; r <= 2; r++) {
            int w = 2 - Math.abs(r);
            g.fill(x - w, y + r, x + w + 1, y + r + 1, f(color));
        }
    }

    /** The verse just sung; empty until the first segment completes. */
    private static Component verse(MagusData d) {
        if (d.ariaProgress() == 0) return Component.literal("…");
        return Component.translatable("aria.fatemagecraft.verse." + ((d.ariaProgress() - 1) % AriaChant.VERSES))
                .withStyle(ChatFormatting.ITALIC);
    }

    /** Text at three-quarter size, for labels that should not compete with the gauges. */
    private static void small(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75f, 0.75f);
        g.text(font, text, 0, 0, f(color), true);
        g.pose().popMatrix();
    }
}
