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
    private static final RenderType GLOW = RenderTypes.entityTranslucentEmissive(tex("glow"));
    private static final int FULL_BRIGHT = 0xF000F0;

    private record Effect(VfxPayload p, int[] age) {
        int ticks() { return age[0]; }
    }

    private static final List<Effect> EFFECTS = new ArrayList<>();

    // =====================================================================================
    // Lifecycle
    // =====================================================================================

    public static void handle(VfxPayload p, IPayloadContext ctx) {
        if (p.kind() == VfxPayload.Kind.CIRCLE_STOP || p.kind() == VfxPayload.Kind.CIRCLE) {
            EFFECTS.removeIf(e -> e.p().kind() == VfxPayload.Kind.CIRCLE && e.p().entity() == p.entity());
        }
        if (p.kind() != VfxPayload.Kind.CIRCLE_STOP) EFFECTS.add(new Effect(p, new int[]{0}));
    }

    public static void tick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().level == null) {
            EFFECTS.clear();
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
                case SHOCKWAVE -> shockwave(event, pose, cam, camRot, e, t);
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
        ribbon(ev, pose, GLOW, from, to, 0.12f * w, 0f, 0xFFFFFFFF, fade);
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
