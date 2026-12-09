package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.network.VfxPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Client-side rendered effects, started by {@link VfxPayload}s and drawn every frame through
 * {@link SubmitCustomGeometryEvent} as textured, full-bright, camera-relative geometry:
 * <ul>
 *   <li><b>Magic circle</b>: two counter-rotating rune circles under a chanting magus.</li>
 *   <li><b>Beam</b>: the Jeweled Sword's prismatic ribbon from the hand to the target.</li>
 *   <li><b>Shockwave</b>: an expanding ring on the ground plus a flash, for jewel bursts.</li>
 *   <li><b>Mystic Eyes</b>, on the target: Yvette's three-triangle sign (Flame), Fujino's red and
 *   green spirals (Distortion), the point of death (Death Perception, for the attacker), soft
 *   glows (Seeing Emotions, for the seer), and the gap-fills: chain rings (Binding) and a golden
 *   ring over a thrall (Enchantment). Petrification's stages go to {@link StoneLayer}.</li>
 * </ul>
 * Textures are painted in Blockbench (textures/vfx).
 */
public final class VfxRenderer {
    private VfxRenderer() {}

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/vfx/" + name + ".png");
    }

    private static final RenderType CIRCLE = RenderTypes.entityTranslucentEmissive(tex("magic_circle"));
    private static final RenderType RING = RenderTypes.entityTranslucentEmissive(tex("aria_ring"));
    private static final RenderType SHOCK = RenderTypes.entityTranslucentEmissive(tex("shockwave"));
    private static final RenderType BEAM = RenderTypes.entityTranslucentEmissive(tex("beam"));
    private static final RenderType TENDRIL = RenderTypes.entityTranslucentEmissive(tex("shadow_tendril"));
    static final RenderType GLOW = RenderTypes.entityTranslucentEmissive(tex("glow"));
    /** Soft-edged strokes: the glow's cross-section (same texture, sampled across its middle). */
    static final RenderType SOFT = GLOW;
    private static final int FULL_BRIGHT = 0xF000F0;

    private record Effect(VfxPayload p, int[] age) {
        int ticks() { return age[0]; }
    }

    private static final List<Effect> EFFECTS = new ArrayList<>();
    /** Petrification: entity id -> {stage, game time it lapses}. */
    private static final java.util.Map<Integer, long[]> STONE = new java.util.HashMap<>();

    /** The stone stage the server last sent for this entity, or 0. */
    public static int stoneStage(int entityId) {
        long[] s = STONE.get(entityId);
        var level = Minecraft.getInstance().level;
        if (s == null || level == null) return 0;
        if (level.getGameTime() > s[1]) { STONE.remove(entityId); return 0; }
        return (int) s[0];
    }

    // =====================================================================================
    // Lifecycle
    // =====================================================================================

    public static void handle(VfxPayload p, IPayloadContext ctx) {
        if (p.kind() == VfxPayload.Kind.STONE) {
            var level = Minecraft.getInstance().level;
            if (level != null) STONE.put(p.entity(), new long[]{Math.round(p.size()), level.getGameTime() + p.duration()});
            return;
        }
        if (p.kind() == VfxPayload.Kind.HALO || p.kind() == VfxPayload.Kind.DISTORTION || p.kind() == VfxPayload.Kind.CHAINS)
            EFFECTS.removeIf(e -> e.p().kind() == p.kind() && e.p().entity() == p.entity());   // one at a time per target
        if (p.kind() == VfxPayload.Kind.CIRCLE_STOP || p.kind() == VfxPayload.Kind.CIRCLE) {
            EFFECTS.removeIf(e -> e.p().kind() == VfxPayload.Kind.CIRCLE && e.p().entity() == p.entity());
        }
        if (p.kind() != VfxPayload.Kind.CIRCLE_STOP) EFFECTS.add(new Effect(p, new int[]{0}));
    }

    public static void tick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().level == null) {
            EFFECTS.clear();
            STONE.clear();
            return;
        }
        if (Minecraft.getInstance().isPaused()) return;
        for (Iterator<Effect> it = EFFECTS.iterator(); it.hasNext(); ) {
            Effect e = it.next();
            if (++e.age()[0] > e.p().duration()) it.remove();
        }
    }

    // =====================================================================================
    // Rendering
    // =====================================================================================

    public static void submit(SubmitCustomGeometryEvent event) {
        if (EFFECTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        Quaternionf camRot = event.getLevelRenderState().cameraRenderState.orientation;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        PoseStack pose = event.getPoseStack();
        for (Effect e : EFFECTS) {
            float t = e.ticks() + pt;
            switch (e.p().kind()) {
                case CIRCLE -> circle(event, pose, cam, e, t, pt);
                case BEAM -> beam(event, pose, cam, camRot, e, t, pt);
                case HOLY_BEAM -> holyBeam(event, pose, cam, e, t, pt);
                case SHOCKWAVE -> shockwave(event, pose, cam, camRot, e, t);
                case FLAME_SIGN -> flameSign(event, pose, cam, camRot, e, t, pt);
                case DISTORTION -> distortion(event, pose, cam, camRot, e, t, pt);
                case MARK -> mark(event, pose, cam, camRot, e, t, pt);
                case DEATH_POINT -> deathPoint(event, pose, cam, camRot, e, t);
                case CHAINS -> chains(event, pose, cam, e, t, pt);
                case HALO -> halo(event, pose, cam, e, t, pt);
                case TENDRIL -> tendril(event, pose, cam, e, t, pt);
                default -> {}
            }
        }
    }

    /** Two rune circles at the caster's feet, growing in, counter-rotating, fading at the end. */
    private static void circle(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Effect e, float t, float pt) {
        Entity caster = Minecraft.getInstance().level.getEntity(e.p().entity());
        if (caster == null) return;
        Vec3 at = caster.getPosition(pt).subtract(cam);
        float grow = Mth.clamp(t / 6f, 0f, 1f);
        float fade = Mth.clamp((e.p().duration() - t) / 4f + 0.25f, 0.25f, 1f);
        float radius = (1.1f + 0.14f * e.p().size()) * (0.4f + 0.6f * grow);
        int color = e.p().color();
        float a = fade * (0.75f + 0.25f * Mth.sin(t * 0.4f));

        pose.pushPose();
        pose.translate(at.x, at.y + 0.03, at.z);
        pose.rotate(new Quaternionf().rotateY(t * 0.05f));
        flatQuad(ev, pose, CIRCLE, radius, color, a);
        pose.popPose();

        pose.pushPose();
        pose.translate(at.x, at.y + 0.06 + 0.05 * Mth.sin(t * 0.2f), at.z);
        pose.rotate(new Quaternionf().rotateY(-t * 0.09f));
        flatQuad(ev, pose, RING, radius * 0.62f, 0xFFFFFFFF, a * 0.9f);
        pose.popPose();
    }

    /** Prismatic ribbon from the caster's hand to the stored end point, always facing the camera. */
    private static void beam(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Quaternionf camRot, Effect e, float t, float pt) {
        Entity caster = Minecraft.getInstance().level.getEntity(e.p().entity());
        if (!(caster instanceof LivingEntity living)) return;
        Vec3 look = living.getViewVector(pt);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 from = living.getEyePosition(pt).add(look.scale(0.6)).add(right.scale(0.25)).subtract(0, 0.25, 0).subtract(cam);
        Vec3 to = e.p().b().subtract(cam);
        float fade = 1f - Mth.clamp(t / (e.p().duration() + 1f), 0f, 1f);
        float scroll = t * 0.12f;
        float w = e.p().size() > 0 ? e.p().size() : 1f;
        ribbon(ev, pose, BEAM, from, to, 0.34f * w, scroll, e.p().color(), 0.85f * fade);
        int c = e.p().color();
        boolean dark = Math.max(c >> 16 & 0xFF, Math.max(c >> 8 & 0xFF, c & 0xFF)) < 0x40;   // Excalibur Morgan: black, a red heart
        ribbon(ev, pose, GLOW, from, to, 0.12f * w, 0f, dark ? 0xFF000000 | com.fatemagecraft.grail.NoblePhantasm.MORGAN_RED : 0xFFFFFFFF, fade);
    }

    /** Excalibur: a torrent of light in the given colour round a white-hot core, from the caster's sword arm. */
    private static void holyBeam(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Effect e, float t, float pt) {
        Entity caster = Minecraft.getInstance().level.getEntity(e.p().entity());
        if (!(caster instanceof LivingEntity living)) return;
        Vec3 to = e.p().b().subtract(cam);
        Vec3 from = living.getPosition(pt).add(0, living.getBbHeight() * 0.75, 0).subtract(cam);
        float fade = 1f - Mth.clamp(t / (e.p().duration() + 1f), 0f, 1f);
        float w = e.p().size() > 0 ? e.p().size() : 1f;
        float swell = 0.85f + 0.15f * Mth.sin(t * 0.9f);
        ribbon(ev, pose, GLOW, from, to, 0.6f * w * swell, 0f, e.p().color(), 0.3f * fade);   // the haze round the torrent
        ribbon(ev, pose, GLOW, from, to, 0.34f * w * swell, 0f, e.p().color(), 0.75f * fade);
        ribbon(ev, pose, BEAM, from, to, 0.24f * w, t * 0.2f, e.p().color(), 0.9f * fade);   // the surging body of light
        int c = e.p().color();
        boolean dark = Math.max(c >> 16 & 0xFF, Math.max(c >> 8 & 0xFF, c & 0xFF)) < 0x40;   // Excalibur Morgan: black, a red heart
        ribbon(ev, pose, GLOW, from, to, 0.12f * w, 0f, dark ? 0xFF000000 | com.fatemagecraft.grail.NoblePhantasm.MORGAN_RED : 0xFFFFFFFF, fade);
    }

    /**
     * Shadow Tendril: a dark ribbon from the caster's chest that shoots out to the stored end in the
     * first third of its life, writhing side to side and tapering to a spear point, then draws back.
     * The look is a gap-fill after Sakura's shadow in Heaven's Feel.
     */
    private static void tendril(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Effect e, float t, float pt) {
        Entity caster = Minecraft.getInstance().level.getEntity(e.p().entity());
        if (!(caster instanceof LivingEntity living)) return;
        Vec3 from = living.getPosition(pt).add(0, living.getBbHeight() * 0.55, 0).subtract(cam);
        Vec3 to = e.p().b().subtract(cam);
        float life = e.p().duration();
        float reach = Mth.clamp(t / (life / 3f), 0f, 1f) * Mth.clamp((life - t) / (life / 3f), 0f, 1f) * 1.5f;
        reach = Math.min(1f, reach);
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() < 1e-4 || reach <= 0) return;
        Vec3 side = d.cross(new Vec3(0, 1, 0));
        side = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
        Vec3 up = side.cross(d).normalize();
        int n = 14;
        Vec3 prev = from;
        for (int i = 1; i <= n; i++) {
            float k = i / (float) n * reach;
            float sway = Mth.sin(t * 0.7f - i * 0.9f) * 0.22f * (1f - k) * k * 4f;
            float lift = Mth.cos(t * 0.5f - i * 0.7f) * 0.12f * (1f - k) * k * 4f;
            Vec3 p = from.add(d.scale(k)).add(side.scale(sway)).add(up.scale(lift));
            float width = 0.42f * (1f - 0.85f * i / n);
            ribbon(ev, pose, TENDRIL, prev, p, width, t * 0.1f + i, e.p().color(), 0.95f);
            prev = p;
        }
    }

    /** A ground ring expanding to the stored radius, with a flash at the centre. */
    private static void shockwave(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Quaternionf camRot, Effect e, float t) {
        Vec3 at = e.p().a().subtract(cam);
        float k = Mth.clamp(t / e.p().duration(), 0f, 1f);
        float ease = 1f - (1f - k) * (1f - k);
        float radius = e.p().size() * (0.15f + 0.85f * ease);
        float a = 1f - k;
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        flatQuad(ev, pose, SHOCK, radius, e.p().color(), a);
        pose.popPose();
        // the same ring facing the camera, so a burst at eye height still reads as a shockwave
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.rotate(camRot);
        billboard(ev, pose, SHOCK, radius * 0.8f, e.p().color(), a * 0.8f);
        pose.popPose();
        if (t < 6) {
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.rotate(camRot);
            float s = e.p().size() * 0.45f * (1f + t / 6f);
            billboard(ev, pose, GLOW, s, e.p().color(), 1f - t / 6f);
            pose.popPose();
        }
    }

    // =====================================================================================
    // Mystic Eyes
    // =====================================================================================

    private static LivingEntity living(Effect e) {
        return Minecraft.getInstance().level.getEntity(e.p().entity()) instanceof LivingEntity l && l.isAlive() ? l : null;
    }

    /** Places the pose at the target's middle, a little toward the camera, facing it. */
    private static boolean facing(PoseStack pose, Vec3 cam, Quaternionf camRot, LivingEntity t, float pt) {
        Vec3 mid = t.getPosition(pt).add(0, t.getBbHeight() / 2, 0).subtract(cam);
        Vec3 toward = mid.normalize().scale(-Math.min(t.getBbWidth() * 0.6, mid.length() * 0.5));
        pose.pushPose();
        pose.translate(mid.x + toward.x, mid.y + toward.y, mid.z + toward.z);
        pose.rotate(camRot);
        return true;
    }

    /**
     * Flame: Yvette's ruby eye "projects a symbol of three overlapping triangles on a target before
     * setting it aflame". Three triangles turned 40 degrees apart, red over a white-hot core.
     */
    private static void flameSign(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Quaternionf camRot, Effect e, float t, float pt) {
        LivingEntity target = living(e);
        if (target == null) return;
        float dur = e.p().duration();
        float grow = Mth.clamp(t / 5f, 0, 1), fade = Mth.clamp((dur - t) / 5f, 0, 1);
        float r = Math.max(0.35f, target.getBbHeight() * 0.38f) * (0.6f + 0.4f * grow);
        facing(pose, cam, camRot, target, pt);
        for (int k = 0; k < 3; k++) {
            float rot = t * 0.02f + k * Mth.PI * 2 / 9;
            for (int i = 0; i < 3; i++) {
                float a0 = rot + i * Mth.PI * 2 / 3 + Mth.PI / 2, a1 = a0 + Mth.PI * 2 / 3;
                float x0 = Mth.cos(a0) * r, y0 = Mth.sin(a0) * r, x1 = Mth.cos(a1) * r, y1 = Mth.sin(a1) * r;
                line2d(ev, pose, GLOW, x0, y0, x1, y1, 0.09f, e.p().color(), 0.8f * fade);
                line2d(ev, pose, SOFT, x0, y0, x1, y1, 0.025f, 0xFFFFE8D8, fade);
            }
        }
        pose.popPose();
    }

    /**
     * Distortion: "When perceived by Shiki, the bending appears as red and green spirals"; "her
     * left eye twists leftwards and her right eye twists right" - two spirals turning opposite ways
     * about the axis on the target.
     */
    private static void distortion(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Quaternionf camRot, Effect e, float t, float pt) {
        LivingEntity target = living(e);
        if (target == null) return;
        float dur = e.p().duration();
        float a = Mth.clamp(t / 3f, 0, 1) * Mth.clamp((dur - t) / 3f, 0, 1);
        float R = Math.max(0.4f, target.getBbHeight() * 0.42f);
        facing(pose, cam, camRot, target, pt);
        for (int s = 0; s < 2; s++) {
            int col = s == 0 ? 0xFFD81E2A : 0xFF2ED85A;
            float dir = s == 0 ? 1 : -1, spin = dir * t * 0.35f, off = (s == 0 ? -1 : 1) * R * 0.08f;
            int n = 48;
            float px = off, py = 0;
            for (int i = 1; i <= n; i++) {
                float f = i / (float) n, ang = spin + dir * f * Mth.PI * 5, rr = R * f;
                float x = off + Mth.cos(ang) * rr, y = Mth.sin(ang) * rr;
                line2d(ev, pose, GLOW, px, py, x, y, 0.07f, col, 0.85f * a);
                line2d(ev, pose, SOFT, px, py, x, y, 0.02f, 0xFFFFFFFF, 0.6f * a);
                px = x; py = y;
            }
        }
        pose.popPose();
    }

    /** Seeing Emotions: a soft glow over the creature in what it feels toward the seer. */
    private static void mark(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Quaternionf camRot, Effect e, float t, float pt) {
        LivingEntity target = living(e);
        if (target == null) return;
        float dur = e.p().duration();
        float a = Mth.clamp(t / 3f, 0, 1) * Mth.clamp((dur - t) / 3f, 0, 1);
        Vec3 at = target.getPosition(pt).add(0, target.getBbHeight() * 0.6, 0).subtract(cam);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.rotate(camRot);
        billboard(ev, pose, GLOW, Math.max(0.5f, target.getBbHeight() * 0.55f), e.p().color(), 0.45f * a);
        pose.popPose();
    }

    /** Death Perception: the point of death where the blow went in - a dark point, a pale flash. */
    private static void deathPoint(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Quaternionf camRot, Effect e, float t) {
        float k = t / e.p().duration();
        Vec3 at = e.p().a().subtract(cam);
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.rotate(camRot);
        billboard(ev, pose, GLOW, 0.25f + 0.2f * k, 0xFFB8D8FF, 0.5f * (1 - k));
        dot2d(ev, pose, SOFT, 0, 0, 0.09f * (1 - 0.5f * k), 0xFF04040A, 1 - k * k);
        pose.popPose();
    }

    /** Binding (gap-fill): two chain rings closing in around the target. */
    private static void chains(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Effect e, float t, float pt) {
        LivingEntity target = living(e);
        if (target == null) return;
        float k = Mth.clamp(t / e.p().duration(), 0, 1);
        float r = target.getBbWidth() * (1.0f - 0.35f * k) + 0.1f;
        Vec3 base = target.getPosition(pt).subtract(cam);
        for (int ring = 0; ring < 2; ring++) {
            double y = target.getBbHeight() * (ring == 0 ? 0.35 : 0.7);
            int links = 14;
            for (int i = 0; i < links; i++) {
                float a0 = (i + 0.15f) / links * Mth.PI * 2 + t * 0.03f * (ring == 0 ? 1 : -1), a1 = a0 + 0.7f / links * Mth.PI * 2;
                double tilt = (ring == 0 ? 0.08 : -0.08);
                Vec3 p0 = base.add(Mth.cos(a0) * r, y + Mth.sin(a0) * tilt, Mth.sin(a0) * r);
                Vec3 p1 = base.add(Mth.cos(a1) * r, y + Mth.sin(a1) * tilt, Mth.sin(a1) * r);
                line(ev, pose, GLOW, p0, p1, i % 2 == 0 ? 0.16f : 0.1f, 0xFF4A5468, 0.6f);   // dark under-stroke so the links read on any colour
                line(ev, pose, SOFT, p0, p1, i % 2 == 0 ? 0.1f : 0.06f, e.p().color(), 1f - k * 0.2f);
            }
        }
    }

    /** Enchantment (gap-fill): a slow golden rune ring over a thrall's head while it serves. */
    private static void halo(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Effect e, float t, float pt) {
        Entity m = Minecraft.getInstance().level.getEntity(e.p().entity());
        if (!(m instanceof LivingEntity l) || !l.isAlive()) { e.age()[0] = Integer.MAX_VALUE - 1; return; }
        Vec3 at = m.getPosition(pt).add(0, m.getBbHeight() + 0.25, 0).subtract(cam);
        float a = Mth.clamp(t / 10f, 0, 1) * Mth.clamp((e.p().duration() - t) / 20f, 0, 1);
        pose.pushPose();
        pose.translate(at.x, at.y + 0.03 * Mth.sin(t * 0.1f), at.z);
        pose.rotate(new Quaternionf().rotateY(t * 0.03f));
        flatQuad(ev, pose, RING, Math.max(0.3f, m.getBbWidth() * 0.55f), e.p().color(), 0.8f * a);
        pose.popPose();
    }

    // =====================================================================================
    // Geometry helpers
    // =====================================================================================

    /** Horizontal square of half-size {@code r}, both windings so it shows from above and below. */
    private static void flatQuad(SubmitCustomGeometryEvent ev, PoseStack pose, RenderType type, float r, int argb, float alpha) {
        ev.getSubmitNodeCollector().submitCustomGeometry(pose, type, (p, b) -> {
            v(b, p, -r, 0, -r, 0, 0, argb, alpha);
            v(b, p, -r, 0, r, 0, 1, argb, alpha);
            v(b, p, r, 0, r, 1, 1, argb, alpha);
            v(b, p, r, 0, -r, 1, 0, argb, alpha);
            v(b, p, r, 0, -r, 1, 0, argb, alpha);
            v(b, p, r, 0, r, 1, 1, argb, alpha);
            v(b, p, -r, 0, r, 0, 1, argb, alpha);
            v(b, p, -r, 0, -r, 0, 0, argb, alpha);
        });
    }

    /** Camera-facing square (caller has already rotated by the camera orientation). */
    private static void billboard(SubmitCustomGeometryEvent ev, PoseStack pose, RenderType type, float r, int argb, float alpha) {
        ev.getSubmitNodeCollector().submitCustomGeometry(pose, type, (p, b) -> {
            v(b, p, -r, -r, 0, 0, 1, argb, alpha);
            v(b, p, r, -r, 0, 1, 1, argb, alpha);
            v(b, p, r, r, 0, 1, 0, argb, alpha);
            v(b, p, -r, r, 0, 0, 0, argb, alpha);
        });
    }

    /**
     * A flat strip from {@code a} to {@code b} (camera-relative), turned to face the camera,
     * {@code width} wide, in one-block tiles. U runs along the strip, V across it.
     */
    private static void ribbon(SubmitCustomGeometryEvent ev, PoseStack pose, RenderType type, Vec3 a, Vec3 b,
                               float width, float scroll, int argb, float alpha) {
        Vec3 d = b.subtract(a);
        double len = d.length();
        if (len < 1e-3) return;
        // Side vector: perpendicular to the beam and to the line of sight (camera at origin).
        Vec3 side = d.cross(a.add(d.scale(0.5))).normalize().scale(width / 2);
        int tiles = Math.max(1, (int) Math.ceil(len));
        ev.getSubmitNodeCollector().submitCustomGeometry(pose, type, (p, buf) -> {
            for (int i = 0; i < tiles; i++) {
                Vec3 s0 = a.add(d.scale(i / (double) tiles));
                Vec3 s1 = a.add(d.scale((i + 1) / (double) tiles));
                // Tiles alternate direction so the pattern flows continuously; the shimmer comes
                // from the per-tile alpha wave instead of UV scrolling (textures here don't wrap).
                float u0 = (i % 2 == 0) ? 0f : 1f, u1 = 1f - u0;
                float wave = 0.75f + 0.25f * Mth.sin(scroll * 8f - i * 0.9f);
                for (int pass = 0; pass < 2; pass++) { // both windings
                    Vec3 l0 = s0.add(side), r0 = s0.subtract(side), l1 = s1.add(side), r1 = s1.subtract(side);
                    if (pass == 0) {
                        v(buf, p, l0, u0, 0, argb, alpha * wave); v(buf, p, r0, u0, 1, argb, alpha * wave);
                        v(buf, p, r1, u1, 1, argb, alpha * wave); v(buf, p, l1, u1, 0, argb, alpha * wave);
                    } else {
                        v(buf, p, l1, u1, 0, argb, alpha * wave); v(buf, p, r1, u1, 1, argb, alpha * wave);
                        v(buf, p, r0, u0, 1, argb, alpha * wave); v(buf, p, l0, u0, 0, argb, alpha * wave);
                    }
                }
            }
        });
    }

    /**
     * A soft stroke from {@code a} to {@code b} (camera-relative), turned to face the camera,
     * sampling the texture across its middle so the edges fall off and the ends don't.
     */
    static void line(SubmitCustomGeometryEvent ev, PoseStack pose, RenderType type, Vec3 a, Vec3 b, float width, int argb, float alpha) {
        Vec3 d = b.subtract(a);
        if (d.lengthSqr() < 1e-8 || alpha <= 0) return;
        Vec3 side = d.cross(a.add(d.scale(0.5))).normalize().scale(width / 2);
        if (!Double.isFinite(side.x)) return;
        ev.getSubmitNodeCollector().submitCustomGeometry(pose, type, (p, buf) -> {
            Vec3 l0 = a.add(side), r0 = a.subtract(side), l1 = b.add(side), r1 = b.subtract(side);
            v(buf, p, l0, 0.5f, 0, argb, alpha); v(buf, p, r0, 0.5f, 1, argb, alpha);
            v(buf, p, r1, 0.5f, 1, argb, alpha); v(buf, p, l1, 0.5f, 0, argb, alpha);
            v(buf, p, l1, 0.5f, 0, argb, alpha); v(buf, p, r1, 0.5f, 1, argb, alpha);
            v(buf, p, r0, 0.5f, 1, argb, alpha); v(buf, p, l0, 0.5f, 0, argb, alpha);
        });
    }

    /** A soft stroke in the camera-facing plane (caller has rotated by the camera orientation). */
    static void line2d(SubmitCustomGeometryEvent ev, PoseStack pose, RenderType type, float x0, float y0, float x1, float y1,
                       float width, int argb, float alpha) {
        float dx = x1 - x0, dy = y1 - y0, len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f || alpha <= 0) return;
        float nx = -dy / len * width / 2, ny = dx / len * width / 2;
        ev.getSubmitNodeCollector().submitCustomGeometry(pose, type, (p, b) -> {
            v(b, p, x0 + nx, y0 + ny, 0, 0.5f, 0, argb, alpha);
            v(b, p, x0 - nx, y0 - ny, 0, 0.5f, 1, argb, alpha);
            v(b, p, x1 - nx, y1 - ny, 0, 0.5f, 1, argb, alpha);
            v(b, p, x1 + nx, y1 + ny, 0, 0.5f, 0, argb, alpha);
        });
    }

    /** A thin circle of {@code segments} strokes in the camera-facing plane. */
    static void ring2d(SubmitCustomGeometryEvent ev, PoseStack pose, RenderType type, float r, float width, int segments, int argb, float alpha) {
        for (int i = 0; i < segments; i++) {
            float a0 = i * Mth.PI * 2 / segments, a1 = (i + 1) * Mth.PI * 2 / segments;
            line2d(ev, pose, type, Mth.cos(a0) * r, Mth.sin(a0) * r, Mth.cos(a1) * r, Mth.sin(a1) * r, width, argb, alpha);
        }
    }

    /** A soft dot of radius {@code r} at (x, y) in the camera-facing plane. */
    static void dot2d(SubmitCustomGeometryEvent ev, PoseStack pose, RenderType type, float x, float y, float r, int argb, float alpha) {
        pose.pushPose();
        pose.translate(x, y, 0);
        billboard(ev, pose, type, r, argb, alpha);
        pose.popPose();
    }

    private static void v(VertexConsumer b, PoseStack.Pose p, Vec3 pos, float u, float v, int argb, float alpha) {
        v(b, p, (float) pos.x, (float) pos.y, (float) pos.z, u, v, argb, alpha);
    }

    private static void v(VertexConsumer b, PoseStack.Pose p, float x, float y, float z, float u, float v, int argb, float alpha) {
        int a = Mth.clamp((int) (((argb >>> 24) & 0xFF) * alpha), 0, 255);
        b.addVertex(p, x, y, z)
                .setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(p, 0f, 1f, 0f);
    }
}
