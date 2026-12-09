package com.fatemagecraft.client;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.projection.ProjectionRegistry;
import com.fatemagecraft.projection.RealityMarbleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Unlimited Blade Works, drawn over the world: a ring of heatless fire runs out from the magus,
 * and behind it the wasteland appears under a dome of Shirou's burning twilight or Archer's smog.
 * After the TYPE-MOON wiki: "an open, barren desert with monolithic black gears gyrating in the
 * distance", swords "anchored in the ground like grave markers", "a hill of swords that spreads
 * infinitely"; the anime rolls the earth away in low hills to the horizon. So: cracked earth,
 * swords standing nearly upright, low hills at the edge with more swords on them, and great black
 * gears turning far off in the sky (the hills' and gears' sizes and counts are gap-fills).
 * Everything is full-bright; nothing in the world is changed.
 */
public class RealityMarbleRenderer extends EntityRenderer<RealityMarbleEntity, RealityMarbleRenderer.State> {
    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/vfx/" + name + ".png");
    }

    // Opaque, unlit and depth-writing once fully open, so the world (and its clouds) behind stays hidden.
    private static final RenderType SKY_TWILIGHT = RenderTypes.beaconBeam(tex("ubw_sky_twilight"), false);
    private static final RenderType SKY_EMBERS = RenderTypes.beaconBeam(tex("ubw_sky_embers"), false);
    private static final RenderType GROUND = RenderTypes.beaconBeam(tex("ubw_ground"), false);
    private static final RenderType SKY_TWILIGHT_FADING = RenderTypes.entityTranslucentEmissive(tex("ubw_sky_twilight"));
    private static final RenderType SKY_EMBERS_FADING = RenderTypes.entityTranslucentEmissive(tex("ubw_sky_embers"));
    private static final RenderType GROUND_FADING = RenderTypes.entityTranslucentEmissive(tex("ubw_ground"));
    // Cutout, not translucent: overlapping gears must depth-test, or their draw order flickers.
    private static final RenderType GEAR = RenderTypes.entityCutout(tex("ubw_gear"));
    private static final RenderType GEAR_FADING = RenderTypes.entityTranslucentEmissive(tex("ubw_gear"));
    private static final RenderType FIRE = RenderTypes.entityTranslucentEmissive(tex("ubw_fire"));
    private static final RenderType ASH = RenderTypes.entityCutout(
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/particle/stone_chip_1.png"));
    private static final Vector3f BLADE_AXIS = new Vector3f(1, 1, 0).normalize();
    private static final int SWORDS = 160, GEARS = 7, HILLS = 14, HILL_SWORDS = 3, ASH_FLAKES = 480;

    public static class State extends EntityRenderState {
        public int phase, landscape, seed;
        public float phaseAge;
        public final List<ItemStackRenderState> blades = new ArrayList<>();
    }

    private final ItemModelResolver items;

    public RealityMarbleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
    }

    @Override protected int getBlockLightLevel(RealityMarbleEntity entity, BlockPos pos) { return 15; }
    @Override public State createRenderState() { return new State(); }
    @Override protected boolean affectedByCulling(RealityMarbleEntity e) { return false; }   // the dome surrounds the camera

    @Override
    public void extractRenderState(RealityMarbleEntity e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.phase = e.phase();
        s.landscape = e.landscape();
        s.seed = e.getId();
        s.phaseAge = e.tickCount - e.clientPhaseStart + partial;
        List<ItemStack> stacks = new ArrayList<>(List.of(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.DIAMOND_SWORD),
                new ItemStack(Items.NETHERITE_SWORD), new ItemStack(Items.GOLDEN_SWORD), new ItemStack(Items.STONE_SWORD),
                new ItemStack(ProjectionRegistry.KANSHOU.get()), new ItemStack(ProjectionRegistry.BAKUYA.get()),
                new ItemStack(ProjectionRegistry.CALADBOLG.get()), new ItemStack(ProjectionRegistry.HRUNTING.get())));
        var player = Minecraft.getInstance().player;
        if (player != null && player.getId() == e.ownerId()) {   // the owner sees their own recorded blades
            List<ItemStack> own = ProjectionRegistry.armory(player).blades();
            for (int i = 0; i < Math.min(16, own.size()); i++) stacks.add(own.get(i));
        }
        while (s.blades.size() < stacks.size()) s.blades.add(new ItemStackRenderState());
        while (s.blades.size() > stacks.size()) s.blades.removeLast();
        for (int i = 0; i < stacks.size(); i++) items.updateForNonLiving(s.blades.get(i), stacks.get(i), ItemDisplayContext.NONE, e);
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float R = RealityMarbleEntity.RADIUS;
        float age = s.phaseAge;
        // How far the wasteland has spread (reveal) and how solid it is (alpha).
        float reveal, alpha, fireR = -1, fireA = 0;
        switch (s.phase) {
            case RealityMarbleEntity.ARIA -> { reveal = 0; alpha = 0; fireR = 1.6f; fireA = Mth.clamp(age / 40f, 0f, 0.6f); }
            case RealityMarbleEntity.FIRE -> {
                float t = Mth.clamp(age / RealityMarbleEntity.FIRE_TICKS, 0f, 1f);
                reveal = R * t; alpha = 1; fireR = Math.max(1.6f, R * t); fireA = 1;
            }
            case RealityMarbleEntity.OPEN -> { reveal = R; alpha = 1; fireR = R; fireA = Mth.clamp(1f - age / 30f, 0f, 1f); }
            default -> { reveal = R; alpha = Mth.clamp(1f - age / RealityMarbleEntity.CLOSING_TICKS, 0f, 1f); }
        }
        boolean twilight = s.landscape == RealityMarbleEntity.TWILIGHT;
        int groundTint = twilight ? 0xFFD2A8 : 0x5C5C60;     // sunlit earth vs cold ash

        if (alpha > 0 && reveal > 0) {
            float domeA = s.phase == RealityMarbleEntity.FIRE ? alpha * reveal / R : alpha;
            boolean solid = domeA >= 0.999f;
            dome(pose, collector, solid ? (twilight ? SKY_TWILIGHT : SKY_EMBERS) : (twilight ? SKY_TWILIGHT_FADING : SKY_EMBERS_FADING), R, domeA);
            ground(pose, collector, alpha >= 0.999f ? GROUND : GROUND_FADING, reveal, groundTint, alpha);
            hills(s, pose, collector, alpha >= 0.999f ? GROUND : GROUND_FADING, reveal, groundTint, alpha, twilight ? 0xF000F0 : 0x900090);
            swords(s, pose, collector, reveal, alpha, twilight ? 0xF000F0 : 0x900090);
            // canon: "monolithic black gears"; a little warmth from the twilight, cold under the smog
            gears(pose, collector, solid ? GEAR : GEAR_FADING, s.seed, R, s.ageInTicks, twilight ? 0x3A2C24 : 0x26282C, solid ? 1f : alpha * domeA);
            if (!twilight && alpha >= 0.999f) ash(pose, collector, s.seed, s.ageInTicks, reveal);
        }
        if (fireR > 0 && fireA > 0) fire(pose, collector, fireR, s.phase == RealityMarbleEntity.ARIA ? 0.7f : 2.6f, s.ageInTicks, fireA);
        super.submit(s, pose, collector, camera);
    }

    /** The sky: a sphere seen from inside, the zenith at the top of the texture, the horizon at the bottom. */
    private static void dome(PoseStack pose, SubmitNodeCollector c, RenderType type, float R, float a) {
        int lon = 32, lat = 12;
        c.submitCustomGeometry(pose, type, (p, b) -> {
            for (int i = 0; i < lon; i++) {
                for (int j = 0; j < lat; j++) {
                    float a0 = i * Mth.TWO_PI / lon, a1 = (i + 1) * Mth.TWO_PI / lon;
                    float t0 = j * Mth.HALF_PI / lat, t1 = (j + 1) * Mth.HALF_PI / lat;   // from the zenith down
                    float u0 = i / (float) lon, u1 = (i + 1) / (float) lon, v0 = j / (float) lat, v1 = (j + 1) / (float) lat;
                    quad(b, p,
                            sph(R, a0, t0), u0, v0, sph(R, a1, t0), u1, v0,
                            sph(R, a1, t1), u1, v1, sph(R, a0, t1), u0, v1, 0xFFFFFF, a);
                }
            }
        });
    }

    private static float[] sph(float R, float az, float polar) {
        return new float[]{R * Mth.sin(polar) * Mth.cos(az), R * Mth.cos(polar) - 0.5f, R * Mth.sin(polar) * Mth.sin(az)};
    }

    /** The cracked earth, in 3-block tiles, out to the revealed radius. */
    private static void ground(PoseStack pose, SubmitNodeCollector c, RenderType type, float reveal, int tint, float a) {
        float cell = 3f, y = 0.03f;
        int n = (int) Math.ceil(RealityMarbleEntity.RADIUS / cell);
        c.submitCustomGeometry(pose, type, (p, b) -> {
            for (int i = -n; i < n; i++) {
                for (int k = -n; k < n; k++) {
                    float x0 = i * cell, z0 = k * cell, x1 = x0 + cell, z1 = z0 + cell;
                    if (Mth.length(x0 + cell / 2, z0 + cell / 2) > reveal) continue;
                    quad(b, p, new float[]{x0, y, z0}, 0, 0, new float[]{x1, y, z0}, 1, 0,
                            new float[]{x1, y, z1}, 1, 1, new float[]{x0, y, z1}, 0, 1, tint, a);
                }
            }
        });
    }

    /** Swords standing in the earth like grave markers, leaning every way. */
    private static void swords(State s, PoseStack pose, SubmitNodeCollector c, float reveal, float a, int light) {
        if (s.blades.isEmpty() || a < 0.3f) return;
        RandomSource rnd = RandomSource.create(s.seed * 31L + 7);
        for (int i = 0; i < SWORDS; i++) {
            float ang = rnd.nextFloat() * Mth.TWO_PI;
            float dist = 5f + Mth.sqrt(rnd.nextFloat()) * (RealityMarbleEntity.RADIUS - 6.5f);   // a clearing round the magus
            // grave markers: nearly upright, one in six leaning hard
            float yaw = rnd.nextFloat() * 360f, tilt = (rnd.nextFloat() - 0.5f) * (rnd.nextInt(6) == 0 ? 50f : 22f);
            float scale = 1.3f + rnd.nextFloat() * 0.7f;
            int which = rnd.nextInt(s.blades.size());
            if (dist > reveal) continue;
            blade(s, pose, c, Mth.cos(ang) * dist, 0, Mth.sin(ang) * dist, yaw, tilt, scale, which, light);
        }
    }

    /** One blade standing point-down at (x, y, z). */
    private static void blade(State s, PoseStack pose, SubmitNodeCollector c, float x, float y, float z,
                              float yaw, float tilt, float scale, int which, int light) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.rotate(new Quaternionf().rotationY(yaw * Mth.DEG_TO_RAD));
        pose.rotate(new Quaternionf().rotationX(tilt * Mth.DEG_TO_RAD));
        pose.translate(0, 0.45f * scale, 0);
        pose.rotate(new Quaternionf().rotationTo(BLADE_AXIS, new Vector3f(0, -1, 0)));
        pose.scale(scale, scale, scale);
        s.blades.get(which).submit(pose, c, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /**
     * Low hills of the same earth near the edge, each a shallow cone, so the wasteland rolls away
     * to the horizon instead of ending in a flat disc; a few swords stand on each.
     */
    private static void hills(State s, PoseStack pose, SubmitNodeCollector c, RenderType type, float reveal, int tint, float a, int light) {
        RandomSource rnd = RandomSource.create(s.seed * 23L + 11);
        float[][] hill = new float[HILLS][];
        for (int i = 0; i < HILLS; i++) {
            float az = (i + rnd.nextFloat() * 0.7f) * Mth.TWO_PI / HILLS;
            float d = RealityMarbleEntity.RADIUS * (0.78f + rnd.nextFloat() * 0.14f);
            hill[i] = new float[]{Mth.cos(az) * d, Mth.sin(az) * d, 3f + rnd.nextFloat() * 3f, 1.2f + rnd.nextFloat() * 2f, d};
        }
        int seg = 12;
        c.submitCustomGeometry(pose, type, (p, b) -> {
            for (float[] h : hill) {
                if (h[4] > reveal) continue;
                float[] top = {h[0], h[3], h[1]};
                for (int k = 0; k < seg; k++) {
                    float a0 = k * Mth.TWO_PI / seg, a1 = (k + 1) * Mth.TWO_PI / seg;
                    float[] p0 = {h[0] + Mth.cos(a0) * h[2], 0.02f, h[1] + Mth.sin(a0) * h[2]};
                    float[] p1 = {h[0] + Mth.cos(a1) * h[2], 0.02f, h[1] + Mth.sin(a1) * h[2]};
                    quad(b, p, p0, p0[0] / 3, p0[2] / 3, p1, p1[0] / 3, p1[2] / 3, top, top[0] / 3, top[2] / 3, top, top[0] / 3, top[2] / 3, tint, a);
                }
            }
        });
        if (s.blades.isEmpty() || a < 0.3f) return;
        for (float[] h : hill) {
            for (int j = 0; j < HILL_SWORDS; j++) {
                float ang = rnd.nextFloat() * Mth.TWO_PI, r = rnd.nextFloat() * 0.6f;
                float yaw = rnd.nextFloat() * 360f, tilt = (rnd.nextFloat() - 0.5f) * 24f, scale = 1.4f + rnd.nextFloat() * 0.8f;
                int which = rnd.nextInt(s.blades.size());
                if (h[4] > reveal) continue;
                blade(s, pose, c, h[0] + Mth.cos(ang) * r * h[2], h[3] * (1 - r) - 0.1f, h[1] + Mth.sin(ang) * r * h[2], yaw, tilt, scale, which, light);
            }
        }
    }

    /** Great gears turning slowly in the sky, facing the heart of the marble. */
    private static void gears(PoseStack pose, SubmitNodeCollector c, RenderType type, int seed, float R, float t, int tint, float a) {
        RandomSource rnd = RandomSource.create(seed * 17L + 3);
        c.submitCustomGeometry(pose, type, (p, b) -> {
            for (int i = 0; i < GEARS; i++) {
                float az = (i + rnd.nextFloat() * 0.6f) * Mth.TWO_PI / GEARS;
                float el = (18 + rnd.nextFloat() * 32) * Mth.DEG_TO_RAD;
                float size = 7f + rnd.nextFloat() * 6f;
                float spin = (i % 2 == 0 ? 1 : -1) * t * (0.004f + rnd.nextFloat() * 0.004f);
                float d = R * (0.70f + 0.025f * i);   // far off, each at its own depth: their planes never cross
                size = Math.min(size, Mth.sqrt(R * R * 0.96f - d * d));   // the whole wheel inside the sky dome
                Vector3f at = new Vector3f(Mth.cos(az) * Mth.cos(el) * d, Mth.sin(el) * d, Mth.sin(az) * Mth.cos(el) * d);
                Vector3f n = new Vector3f(at).normalize();
                Vector3f e1 = new Vector3f(n).cross(0, 1, 0).normalize();
                Vector3f e2 = new Vector3f(e1).cross(n).normalize();
                Vector3f u = new Vector3f(e1).mul(Mth.cos(spin)).add(new Vector3f(e2).mul(Mth.sin(spin))).mul(size);
                Vector3f v = new Vector3f(e2).mul(Mth.cos(spin)).sub(new Vector3f(e1).mul(Mth.sin(spin))).mul(size);
                // One side only, the side facing the heart of the marble: two sides at one depth z-fight.
                float[][] q = {pt(at, u, v, -1, -1), pt(at, u, v, 1, -1), pt(at, u, v, 1, 1), pt(at, u, v, -1, 1)};
                float[][] uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                Vector3f face = new Vector3f(u).cross(v);                    // normal of the 0-1-2-3 winding
                int[] order = face.dot(n) < 0 ? new int[]{0, 1, 2, 3} : new int[]{3, 2, 1, 0};
                int al = Mth.clamp((int) (255 * a), 0, 255);
                for (int k : order)
                    b.addVertex(p, q[k][0], q[k][1], q[k][2]).setColor((tint >> 16) & 0xFF, (tint >> 8) & 0xFF, tint & 0xFF, al)
                            .setUv(uv[k][0], uv[k][1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, -n.x, -n.y, -n.z);
            }
        });
    }

    /** Archer's smog sheds ash: flakes falling slowly, swaying on the wind and tumbling as they go. */
    private static void ash(PoseStack pose, SubmitNodeCollector c, int seed, float t, float reveal) {
        RandomSource rnd = RandomSource.create(seed * 13L + 5);
        float top = 16f;
        c.submitCustomGeometry(pose, ASH, (p, b) -> {
            for (int i = 0; i < ASH_FLAKES; i++) {
                float ang = rnd.nextFloat() * Mth.TWO_PI, dist = Mth.sqrt(rnd.nextFloat()) * reveal * 0.9f;
                float fall = 0.02f + rnd.nextFloat() * 0.03f, phase = rnd.nextFloat() * top, sway = rnd.nextFloat() * Mth.TWO_PI;
                float size = 0.1f + rnd.nextFloat() * 0.1f, spinRate = 0.05f + rnd.nextFloat() * 0.1f;
                float y = top - ((phase + t * fall) % top);                      // falls, then starts again at the top
                float x = Mth.cos(ang) * dist + Mth.sin(t * 0.03f + sway) * 0.8f;
                float z = Mth.sin(ang) * dist + Mth.cos(t * 0.025f + sway) * 0.8f;
                float r1 = t * spinRate + sway, r2 = t * spinRate * 0.7f;
                Vector3f u = new Vector3f(Mth.cos(r1), Mth.sin(r1) * Mth.cos(r2), Mth.sin(r2)).mul(size);
                Vector3f v = new Vector3f(-Mth.sin(r1), Mth.cos(r1) * Mth.cos(r2), Mth.sin(r1) * Mth.sin(r2)).mul(size);
                Vector3f at = new Vector3f(x, y, z);
                quad(b, p, pt(at, u, v, -1, -1), 0, 0, pt(at, u, v, 1, -1), 1, 0, pt(at, u, v, 1, 1), 1, 1, pt(at, u, v, -1, 1), 0, 1, 0xC4C0BA, 1f);
            }
        });
    }

    private static float[] pt(Vector3f at, Vector3f u, Vector3f v, float su, float sv) {
        return new float[]{at.x + u.x * su + v.x * sv, at.y + u.y * su + v.y * sv, at.z + u.z * su + v.z * sv};
    }

    /** The heatless fire: a band of flame standing round the given radius, flickering. */
    private static void fire(PoseStack pose, SubmitNodeCollector c, float r, float h, float t, float a) {
        int seg = Math.max(16, (int) (r * 4));
        int frame = (int) (t / 2);
        c.submitCustomGeometry(pose, FIRE, (p, b) -> {
            for (int i = 0; i < seg; i++) {
                float a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg;
                float u0 = ((i + frame) % 4) / 4f, u1 = u0 + 0.25f;
                float hh = h * (0.85f + 0.3f * Mth.sin(i * 1.7f + t * 0.3f));
                quad(b, p, new float[]{Mth.cos(a0) * r, 0, Mth.sin(a0) * r}, u0, 1, new float[]{Mth.cos(a1) * r, 0, Mth.sin(a1) * r}, u1, 1,
                        new float[]{Mth.cos(a1) * r, hh, Mth.sin(a1) * r}, u1, 0, new float[]{Mth.cos(a0) * r, hh, Mth.sin(a0) * r}, u0, 0, 0xFFFFFF, a);
            }
        });
    }

    /** A two-sided quad. */
    private static void quad(VertexConsumer b, PoseStack.Pose p, float[] q0, float u0, float v0, float[] q1, float u1, float v1,
                             float[] q2, float u2, float v2, float[] q3, float u3, float v3, int rgb, float alpha) {
        int al = Mth.clamp((int) (255 * alpha), 0, 255), r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, bl = rgb & 0xFF;
        float[][] q = {q0, q1, q2, q3};
        float[][] uv = {{u0, v0}, {u1, v1}, {u2, v2}, {u3, v3}};
        for (int k : new int[]{0, 1, 2, 3, 3, 2, 1, 0})
            b.addVertex(p, q[k][0], q[k][1], q[k][2]).setColor(r, g, bl, al).setUv(uv[k][0], uv[k][1])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(p, 0f, 1f, 0f);
    }
}
