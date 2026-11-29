package com.fatemagecraft.magus.circuit;

import com.fatemagecraft.magus.MagusBalance;
import net.minecraft.util.Mth;

import java.util.Random;

/**
 * A magus's own Magic Circuits, laid out as traces on one arm, following ufotable's depiction
 * (Shirou's circuits in UBW): a few thick trunks run down the arm and fork like nerves toward the
 * hand, in straight runs with 45° jogs like circuit-board traces. Circuits are fixed at birth and
 * differ per person, so the layout is seeded per player. More circuits mean more trunks; higher
 * quality means cleaner, more branched ones.
 * <p>
 * The output is two {@link #SIZE}² ARGB layers in box-UV layout for an arm cube drawn at
 * {@link #RES}× the skin's pixel density: {@link #paint} gives the thin white-hot cores, and
 * {@link #glow} gives the soft bloom around them. Pixels are white, and their alpha is their
 * strength, so the renderer tints each layer. Only the four side faces are drawn. They form one
 * strip that wraps around the arm, so traces cross the edges.
 */
public final class CircuitPattern {
    private CircuitPattern() {}

    public static final int RES = 8;
    public static final int DEPTH = 4 * RES, LENGTH = 12 * RES;
    public static final int SIZE = 128;

    public static int width(boolean slim) {
        return (slim ? 3 : 4) * RES;
    }

    /** Columns around the arm: the side-face strip of the box UV, starting at u = 0. */
    public static int around(boolean slim) {
        return 2 * (width(slim) + DEPTH);
    }

    /** The cores: trunks two texels wide, branches one. */
    public static int[] paint(long seed, int circuits, float quality, boolean slim) {
        int[] px = new int[SIZE * SIZE];
        int around = around(slim);
        float q = Mth.clamp((quality - MagusBalance.MIN_QUALITY) / (MagusBalance.MAX_QUALITY - MagusBalance.MIN_QUALITY), 0, 1);
        int trunks = 1 + Math.round(Mth.clamp(circuits, MagusBalance.MIN_CIRCUITS, MagusBalance.MAX_CIRCUITS) / 100f * 5);
        Trace style = new Trace(around, Math.round(190 + 65 * q), 0.25f * (1 - q), 0.015f + 0.03f * q);
        Random r = new Random(seed);

        // Spread evenly around the arm, starting on the first side face (u 0..DEPTH), which faces the
        // camera in first person, so even a single circuit shows.
        int start = DEPTH / 4 + r.nextInt(DEPTH / 2);
        int spacing = around / trunks;
        for (int t = 0; t < trunks; t++) {
            int col = start + t * spacing + (t == 0 ? 0 : r.nextInt(Math.max(1, spacing / 3)));
            walk(px, style, col, r.nextInt(RES), r, 2, 3);
        }
        return px;
    }

    /** The bloom around the cores: a soft fill under them, a bright inner ring and a faint outer one. */
    public static int[] glow(int[] core, boolean slim) {
        int around = around(slim);
        int[] px = new int[core.length];
        for (int i = 0; i < core.length; i++) if (core[i] != 0) px[i] = ((core[i] >>> 24) / 2 << 24) | 0xFFFFFF;
        for (int row = 0; row < LENGTH; row++) {
            for (int col = 0; col < around; col++) {
                int a = core[index(around, col, row)] >>> 24;
                if (a == 0) continue;
                for (int dr = -3; dr <= 3; dr++) {
                    for (int dc = -3; dc <= 3; dc++) {
                        int d = Math.abs(dr) + Math.abs(dc);
                        if (d == 0 || d > 3 || row + dr < 0 || row + dr >= LENGTH) continue;
                        plot(px, around, col + dc, row + dr, a * (4 - d) / 6);
                    }
                }
            }
        }
        return px;
    }

    private record Trace(int around, int strength, float gap, float fork) {}

    /**
     * One trace toward the hand: straight runs with short 45° jogs, forking more often the nearer it
     * gets to the hand, the way the anime's circuits split toward the fingers.
     */
    private static void walk(int[] px, Trace s, int col, int row, Random r, int thickness, int forks) {
        int dir = 0, run = 0;
        boolean broken = false;
        for (; row < LENGTH; row++) {
            if (run-- <= 0) {
                dir = r.nextFloat() < 0.65f ? 0 : (r.nextBoolean() ? 1 : -1);
                run = dir == 0 ? RES + r.nextInt(RES * 2) : 2 + r.nextInt(RES / 2);
                broken = r.nextFloat() < s.gap; // low-quality circuits show as broken dashes
            }
            col += dir;
            if (!broken) {
                for (int k = 0; k < thickness; k++) plot(px, s.around, col + k, row, s.strength);
            }
            float toward = (float) row / LENGTH;
            if (forks > 0 && r.nextFloat() < s.fork * (0.4f + 1.6f * toward)) {
                // The branch peels off diagonally, then runs parallel like the fingers' traces.
                int side = r.nextBoolean() ? 1 : -1;
                int bc = col + (side > 0 ? thickness : -1);
                int br = row + 1;
                for (int k = 0; k < 2 + r.nextInt(RES / 2) && br < LENGTH; k++, br++) {
                    bc += side;
                    plot(px, s.around, bc, br, s.strength * 4 / 5);
                }
                walk(px, s, bc, br, r, 1, forks - 1);
            }
        }
    }

    private static int index(int around, int col, int row) {
        return (DEPTH + row) * SIZE + Math.floorMod(col, around);
    }

    private static void plot(int[] px, int around, int col, int row, int alpha) {
        int i = index(around, col, row);
        if ((px[i] >>> 24) < alpha) px[i] = (alpha << 24) | 0xFFFFFF;
    }
}
