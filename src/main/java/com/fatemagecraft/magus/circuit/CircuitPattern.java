package com.fatemagecraft.magus.circuit;

import com.fatemagecraft.magus.MagusBalance;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * A magus's own Magic Circuits, laid out as traces on one body part (an arm, the torso, a leg),
 * following ufotable's depiction (Shirou's circuits in UBW): a few thick trunks run down the part
 * and fork like nerves toward the hand or foot, in straight runs with 45° jogs like circuit-board
 * traces. Circuits are fixed at birth and differ per person, so the layout is seeded per player.
 * More circuits mean more trunks; higher quality means brighter, more branched ones. On each part
 * they form one unbroken network, and they carry across the joints: leg traces start where the
 * torso's reach the hip ({@link #legStarts}), and a shoulder line crosses from torso to arm at the
 * same height on both ({@link #shoulderRow}).
 * <p>
 * The output is two ARGB layers ({@link #texWidth} × {@link #SIZE}) in box-UV layout for a
 * body-part cube drawn at {@link #RES}× the skin's pixel density: {@link #paint} gives the thin
 * white-hot cores, and {@link #glow} gives the soft bloom around them. Pixels are white, and their
 * alpha is their strength, so the renderer tints each layer. Only the four side faces are drawn.
 * They form one strip that wraps around the part, so traces cross the edges. The strip runs the
 * same way round on every part: the side toward the player's left, the front, the side toward
 * their right, the back (worked out from the tour shots).
 */
public final class CircuitPattern {
    private CircuitPattern() {}

    /** Texels per skin pixel: high enough that 45° jogs read as smooth lines, not steps. */
    public static final int RES = 16;
    public static final int DEPTH = 4 * RES, LENGTH = 12 * RES;
    public static final int SIZE = DEPTH + LENGTH;
    /** Line widths in texels: trunks a quarter of a skin pixel, branches and links an eighth. */
    private static final int TRUNK = RES / 4, BRANCH = RES / 8;
    /** Bloom reach in texels (Manhattan distance). */
    private static final int GLOW = 3 * RES / 8;
    /** Torso and leg box widths in texels: the torso is 8 skin pixels wide, a leg 4, both 4 deep. */
    public static final int TORSO_W = 8 * RES, LEG_W = 4 * RES;

    public static int width(boolean slim) {
        return (slim ? 3 : 4) * RES;
    }

    /** Columns around the arm: the side-face strip of the box UV, starting at u = 0. */
    public static int around(boolean slim) {
        return around(width(slim));
    }

    /** Columns around a box {@code width} texels wide (and {@link #DEPTH} deep). */
    public static int around(int width) {
        return 2 * (width + DEPTH);
    }

    /** Texture width for a box this wide: its side strip, and never under {@link #SIZE}. */
    public static int texWidth(int width) {
        return Math.max(SIZE, around(width));
    }

    /** Body regions a magus's circuits can run through; see {@link #regions}. */
    public static final int RIGHT_ARM = 0, LEFT_ARM = 1, CHEST = 2, BACK = 3, RIGHT_LEG = 4, LEFT_LEG = 5, REGIONS = 6;

    /**
     * Which regions carry this magus's circuits, fixed at birth like the circuits themselves: one
     * person's run down a single leg, another's across the chest and both arms. More circuits reach
     * more of the body: about 2 to 3 regions for the usual 24, all six near 100.
     */
    public static boolean[] regions(long seed, int circuits) {
        Random r = new Random(seed * 0x9E3779B97F4A7C15L + 0x5EED);
        int n = Mth.clamp(1 + Math.round(circuits / 20f) + r.nextInt(2), 1, REGIONS);
        List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
        Collections.shuffle(order, r);
        boolean[] lit = new boolean[REGIONS];
        for (int i = 0; i < n; i++) lit[order.get(i)] = true;
        return lit;
    }

    /**
     * A shoulder link: on row {@code row}, a line from column {@code edge} (where the part touches
     * its neighbour) stepping {@code step} (±1) along the strip until it meets a trace.
     */
    public record Port(int row, int edge, int step) {}

    public static int[] paint(long seed, int circuits, float quality, boolean slim) {
        return paint(seed, circuits, quality, width(slim));
    }

    /** The cores on a box {@code width} texels wide. */
    public static int[] paint(long seed, int circuits, float quality, int width) {
        return paint(seed, circuits, quality, width, 0, around(width), null, List.of());
    }

    /**
     * The cores with every trunk starting in columns {@code lo..hi} of the side strip, e.g. only
     * the torso's front face (the chest) or back face.
     */
    public static int[] paint(long seed, int circuits, float quality, int width, int lo, int hi) {
        return paint(seed, circuits, quality, width, lo, hi, null, List.of());
    }

    /**
     * The cores with the trunks entering at the given top-edge columns instead of spread out by the
     * seed: a leg's trunks start where the torso's traces reach the hip ({@link #legStarts}).
     */
    public static int[] paint(long seed, int circuits, float quality, int width, int @Nullable [] starts) {
        return paint(seed, circuits, quality, width, 0, around(width), starts, List.of());
    }

    /**
     * The full form: trunks in columns {@code lo..hi} or entering at {@code starts}, plus shoulder
     * links ({@code ports}) joining the network to the part's edges.
     */
    public static int[] paint(long seed, int circuits, float quality, int width, int lo, int hi,
                              int @Nullable [] starts, List<Port> ports) {
        int stride = texWidth(width);
        int[] px = new int[stride * SIZE];
        int around = around(width);
        float q = Mth.clamp((quality - MagusBalance.MIN_QUALITY) / (MagusBalance.MAX_QUALITY - MagusBalance.MIN_QUALITY), 0, 1);
        int base = 1 + Math.round(Mth.clamp(circuits, MagusBalance.MIN_CIRCUITS, MagusBalance.MAX_CIRCUITS) / 100f * 5);
        boolean given = starts != null && starts.length > 0;
        int trunks = given ? starts.length
                : Math.max(1, Math.round(base * (hi - lo) / (float) around(4 * RES)));   // as dense per face as on an arm
        // Lower quality: dimmer traces that fork less, never broken ones; circuits are one network.
        Trace style = new Trace(around, stride, Math.round(170 + 85 * q), 0.008f + 0.015f * q);
        Random r = new Random(seed);

        // Spread evenly around the part, starting on the first face of the range (for an arm, the side
        // that faces the camera in first person, so even a single circuit shows). Every trunk enters
        // at the top edge, where the part meets the shoulder or hip, and runs unbroken to the far end.
        int start = lo + DEPTH / 4 + r.nextInt(DEPTH / 2);
        int spacing = (hi - lo) / trunks;
        int[][] paths = new int[trunks][];
        for (int t = 0; t < trunks; t++) {
            int col = given ? starts[t] : start + t * spacing + (t == 0 ? 0 : r.nextInt(Math.max(1, spacing / 3)));
            // Carried-on traces (a leg under the torso) arrive already split, so they fork less.
            paths[t] = walk(px, style, col, 0, r, TRUNK, given ? 1 : 3);
        }
        // Neighbouring trunks are joined by a cross-link high up, like the rungs between circuit-board
        // buses, so every trace on the part flows into one network. Round the whole part, the last
        // trunk links back to the first.
        boolean ring = hi - lo >= around;
        for (int t = 0; t < (ring && trunks > 2 ? trunks : trunks - 1); t++) {
            int[] a = paths[t], b = paths[(t + 1) % trunks];
            int row = RES / 4 + r.nextInt(LENGTH / 3);
            int from = a[row] + TRUNK, span = Math.floorMod(b[row] - from, around);
            for (int c = 0; c <= span; c++) link(px, style, from + c, row);
        }
        // Shoulder links run from the edge inward to the first trace they meet. Every trunk covers
        // every row, so one is always found.
        for (Port p : ports) {
            int[] lit = px.clone();
            for (int c = 0; c < around; c++) {
                int col = p.edge + c * p.step;
                if (c > 0 && lit[index(around, stride, col, p.row)] != 0) break;
                link(px, style, col, p.row);
            }
        }
        return px;
    }

    /** The bloom around the cores: a soft fill under them, then a falloff out to {@link #GLOW}. */
    public static int[] glow(int[] core, boolean slim) {
        return glow(core, width(slim));
    }

    public static int[] glow(int[] core, int width) {
        int around = around(width), stride = texWidth(width);
        int[] px = new int[core.length];
        for (int i = 0; i < core.length; i++) if (core[i] != 0) px[i] = ((core[i] >>> 24) / 2 << 24) | 0xFFFFFF;
        for (int row = 0; row < LENGTH; row++) {
            for (int col = 0; col < around; col++) {
                int a = core[index(around, stride, col, row)] >>> 24;
                if (a == 0) continue;
                for (int dr = -GLOW; dr <= GLOW; dr++) {
                    for (int dc = -GLOW; dc <= GLOW; dc++) {
                        int d = Math.abs(dr) + Math.abs(dc);
                        if (d == 0 || d > GLOW || row + dr < 0 || row + dr >= LENGTH) continue;
                        plot(px, around, stride, col + dc, row + dr, a * (GLOW + 1 - d) / (2 * GLOW));
                    }
                }
            }
        }
        return px;
    }

    private record Trace(int around, int stride, int strength, float fork) {}

    /** One column of a cross-link or shoulder link: {@link #BRANCH} texels tall. */
    private static void link(int[] px, Trace s, int col, int row) {
        for (int k = 0; k < BRANCH && row + k < LENGTH; k++) plot(px, s.around, s.stride, col, row + k, s.strength * 4 / 5);
    }

    /**
     * One unbroken trace toward the hand or foot: straight runs with short 45° jogs, forking more
     * often the nearer it gets to the end, the way the anime's circuits split toward the fingers.
     * Returns the trace's column at each row it covers.
     */
    private static int[] walk(int[] px, Trace s, int col, int row, Random r, int thickness, int forks) {
        int[] path = new int[LENGTH];
        int dir = 0, run = 0;
        for (; row < LENGTH; row++) {
            if (run-- <= 0) {
                dir = r.nextFloat() < 0.65f ? 0 : (r.nextBoolean() ? 1 : -1);
                run = dir == 0 ? RES + r.nextInt(RES * 2) : 2 + r.nextInt(RES / 2);
            }
            if (row > 0) col += dir;   // the first row stays put, so the trace meets the edge square on
            path[row] = col;
            for (int k = 0; k < thickness; k++) plot(px, s.around, s.stride, col + k, row, s.strength);
            float toward = (float) row / LENGTH;
            if (forks > 0 && r.nextFloat() < s.fork * (0.4f + 1.6f * toward)) {
                // The branch peels off diagonally from the trace's edge, then runs parallel like the fingers' traces.
                int side = r.nextBoolean() ? 1 : -1;
                int bc = side > 0 ? col + thickness - BRANCH : col;
                int br = row + 1;
                for (int k = 0; k < RES / 4 + r.nextInt(RES / 2) && br < LENGTH; k++, br++) {
                    bc += side;
                    for (int b = 0; b < BRANCH; b++) plot(px, s.around, s.stride, bc + b, br, s.strength * 4 / 5);
                }
                walk(px, s, bc, br, r, BRANCH, forks - 1);
            }
        }
        return path;
    }

    /**
     * Where a torso side-strip column meets the top of a leg, as that leg's side-strip column, or -1
     * if it lands on the other leg. The left leg sits under the first half of the strip's front,
     * the right leg under the second, and each leg's outer side under the torso's side. Worked out
     * per face, the mapping is a shift: the left leg takes torso columns up to the front's middle
     * unchanged and the back's second half shifted back by two leg widths; the right leg takes the
     * rest shifted back by one leg width.
     */
    public static int legColumn(int torsoCol, boolean left) {
        int d = DEPTH, w = TORSO_W, u = Math.floorMod(torsoCol, around(w));
        if (u < d + w / 2) return left ? u : -1;                  // first side, first half of the front
        if (u < 2 * d + w + w / 2) return left ? -1 : u - LEG_W;   // second half of the front, other side, first half of the back
        return left ? u - 2 * LEG_W : -1;                         // second half of the back
    }

    /**
     * The columns where the torso's traces reach the hip (the first column of each trace on its
     * bottom row), mapped onto one leg's top edge, in order round the leg.
     */
    public static int[] legStarts(int[] torsoCore, boolean left) {
        int around = around(TORSO_W), stride = texWidth(TORSO_W), row = DEPTH + LENGTH - 1;
        List<Integer> cols = new ArrayList<>();
        for (int u = 0; u < around; u++) {
            boolean lit = torsoCore[row * stride + u] != 0;
            boolean litBefore = u > 0 && torsoCore[row * stride + u - 1] != 0;
            int c = legColumn(u, left);
            if (lit && !litBefore && c >= 0) cols.add(c);
        }
        return cols.stream().mapToInt(Integer::intValue).sorted().toArray();
    }

    /**
     * The row where this magus's shoulder line crosses from torso to arm, high on the shoulder;
     * fixed per magus, arm and side (front or back), so the torso and the arm agree on it.
     */
    public static int shoulderRow(long seed, boolean leftArm, boolean back) {
        long h = (seed ^ (leftArm ? 0x51L : 0x52L) ^ (back ? 0xB000L : 0)) * 0x9E3779B97F4A7C15L;
        return RES / 2 + (int) Math.floorMod(h >>> 20, (long) (LENGTH / 6));
    }

    /**
     * The torso's end of a shoulder line: the edge column beside that arm on the front or back, and
     * the step inward. The front runs from the left arm's side to the right arm's; the back the
     * other way.
     */
    public static Port torsoPort(int row, boolean leftArm, boolean back) {
        int d = DEPTH, w = TORSO_W;
        if (!back) return leftArm ? new Port(row, d, 1) : new Port(row, d + w - 1, -1);
        return leftArm ? new Port(row, 2 * d + 2 * w - 1, -1) : new Port(row, 2 * d + w, 1);
    }

    /**
     * The arm's end of a shoulder line: its edge against the torso on the front or back, stepping
     * outward across the arm. The left arm's inner edge ends its front and starts its back; the
     * right arm's the other way round.
     */
    public static Port armPort(int row, boolean leftArm, boolean back, int armWidth) {
        int d = DEPTH, a = armWidth;
        if (!back) return leftArm ? new Port(row, d + a - 1, -1) : new Port(row, d, 1);
        return leftArm ? new Port(row, 2 * d + a, 1) : new Port(row, 2 * d + 2 * a - 1, -1);
    }

    /**
     * Whether every lit texel of a core layer joins up with every other (8-neighbours, wrapping round
     * the part), i.e. the circuits form one network with no stray pieces.
     */
    /** Frames in the prana-flow loop, and the gap between two pulses along a trace, in texels. */
    public static final int FLOW_FRAMES = 6, FLOW_PERIOD = 6 * RES;

    /**
     * One frame of prana running through the circuits: beads of light spaced {@link #FLOW_PERIOD}
     * apart along the traces, measured from the top of the part (shoulder or hip) through every
     * fork and link, so they travel outward as the frames advance. Each bead is a triangle two
     * frame-steps wide, so cross-fading neighbouring frames moves it smoothly.
     */
    public static int[] flow(int[] core, int width, int frame) {
        int around = around(width), stride = texWidth(width);
        int[] dist = new int[core.length];
        java.util.Arrays.fill(dist, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int row = 0; row < LENGTH && queue.isEmpty(); row++) {   // sources: the topmost lit row
            for (int col = 0; col < around; col++) {
                int i = index(around, stride, col, row);
                if (core[i] != 0) { dist[i] = row; queue.add(i); }
            }
        }
        while (!queue.isEmpty()) {
            int i = queue.poll();
            int col = i % stride, row = i / stride - DEPTH;
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    if (row + dr < 0 || row + dr >= LENGTH) continue;
                    int j = index(around, stride, col + dc, row + dr);
                    if (core[j] != 0 && dist[j] < 0) { dist[j] = dist[i] + 1; queue.add(j); }
                }
            }
        }
        int step = FLOW_PERIOD / FLOW_FRAMES;
        int[] px = new int[core.length];
        for (int i = 0; i < core.length; i++) {
            if (dist[i] < 0) continue;
            int off = Math.floorMod(dist[i] - frame * step, FLOW_PERIOD);
            int away = Math.min(off, FLOW_PERIOD - off);
            if (away < step) px[i] = ((core[i] >>> 24) * (step - away) / step) << 24;
        }
        return px;
    }

    public static boolean connected(int[] core, int width) {
        int around = around(width), stride = texWidth(width);
        int seed = -1, total = 0;
        for (int i = 0; i < core.length; i++) if (core[i] != 0) { total++; seed = i; }
        if (total == 0) return true;
        boolean[] seen = new boolean[core.length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(seed);
        seen[seed] = true;
        int reached = 0;
        while (!queue.isEmpty()) {
            int i = queue.poll();
            reached++;
            int col = i % stride, row = i / stride - DEPTH;
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    if (row + dr < 0 || row + dr >= LENGTH) continue;
                    int j = index(around, stride, col + dc, row + dr);
                    if (core[j] != 0 && !seen[j]) { seen[j] = true; queue.add(j); }
                }
            }
        }
        return reached == total;
    }

    private static int index(int around, int stride, int col, int row) {
        return (DEPTH + row) * stride + Math.floorMod(col, around);
    }

    private static void plot(int[] px, int around, int stride, int col, int row, int alpha) {
        int i = index(around, stride, col, row);
        if ((px[i] >>> 24) < alpha) px[i] = (alpha << 24) | 0xFFFFFF;
    }
}
