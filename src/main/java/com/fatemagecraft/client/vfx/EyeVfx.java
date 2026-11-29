package com.fatemagecraft.client.vfx;

import com.fatemagecraft.eye.EyeState;
import com.fatemagecraft.eye.MysticEyeItem;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Quaternionf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What your own open Mystic Eyes show you, drawn on your client only:
 * <ul>
 *   <li><b>Death Perception</b>: the lines of death on what you look at, "solid, black
 *   'zigzagging scribbles'" like cracks; on living things they keep moving, and at night they
 *   "emit a sort of glow".</li>
 *   <li><b>Retrocognition</b>: where creatures went over the last minute, as drifting bubbles
 *   (Karabo Frampton's Transience "shows him visions in the form of bubbles").</li>
 * </ul>
 */
public final class EyeVfx {
    private EyeVfx() {}

    // ---- Death Perception ----
    private static Object lineTarget;              // the Entity or BlockPos the lines are on
    private static List<Vec3[]> lines = List.of(); // polylines, relative to the target's box min corner
    private static long linesAt;

    // ---- Retrocognition: entity id -> sampled positions (oldest first) with their game time ----
    private record Sample(Vec3 pos, long time) {}
    private static final Map<Integer, ArrayDeque<Sample>> TRAILS = new HashMap<>();
    private static final int TRAIL_SECONDS = 60, SAMPLE_TICKS = 20;

    private static MysticEyeType ownOpenEye(Minecraft mc) {
        if (mc.player == null) return null;
        EyeState s = mc.player.getData(ModAttachments.EYES);
        return s.active() && s.eye().getItem() instanceof MysticEyeItem eye ? eye.type() : null;
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        MysticEyeType eye = ownOpenEye(mc);
        long time = mc.level.getGameTime();
        if (eye != MysticEyeType.DEATH_PERCEPTION) lineTarget = null;
        else updateLines(mc, time);
        if (eye != MysticEyeType.RETROCOGNITION) TRAILS.clear();
        else if (time % SAMPLE_TICKS == 0) {
            List<LivingEntity> near = mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(24),
                    e -> e != mc.player && e.isAlive());
            TRAILS.keySet().removeIf(id -> near.stream().noneMatch(e -> e.getId() == id));
            for (LivingEntity e : near.stream().limit(16).toList()) {
                ArrayDeque<Sample> q = TRAILS.computeIfAbsent(e.getId(), k -> new ArrayDeque<>());
                q.addLast(new Sample(e.position().add(0, e.getBbHeight() * 0.5, 0), time));
                while (q.size() > TRAIL_SECONDS * 20 / SAMPLE_TICKS) q.removeFirst();
            }
        }
    }

    private static void updateLines(Minecraft mc, long time) {
        HitResult hit = mc.hitResult;
        Object target = hit instanceof EntityHitResult eh ? eh.getEntity()
                : hit instanceof BlockHitResult bh && hit.getType() == HitResult.Type.BLOCK ? bh.getBlockPos() : null;
        boolean living = target instanceof LivingEntity;
        if (target == null) { lineTarget = null; return; }
        // A thing's lines stay put; a living thing's keep shifting.
        if (target.equals(lineTarget) && !(living && time - linesAt >= 8)) return;
        AABB box = target instanceof Entity e ? e.getBoundingBox() : new AABB((BlockPos) target);
        long seed = target instanceof BlockPos bp ? bp.asLong() : ((Entity) target).getId() * 31L + time / 8;
        lines = scribbles(RandomSource.create(seed), box.getXsize(), box.getYsize(), box.getZsize(), living ? 6 : 4);
        lineTarget = target;
        linesAt = time;
    }

    /** Zigzagging crack-lines across random faces of a w*h*d box, relative to its min corner. */
    private static List<Vec3[]> scribbles(RandomSource r, double w, double h, double d, int count) {
        List<Vec3[]> out = new ArrayList<>();
        for (int n = 0; n < count; n++) {
            int face = r.nextInt(6);
            int steps = 6 + r.nextInt(5);
            Vec3[] pts = new Vec3[steps + 1];
            double u = r.nextDouble(), v = r.nextDouble(), ang = r.nextDouble() * Math.PI * 2;
            for (int i = 0; i <= steps; i++) {
                pts[i] = onFace(face, Mth.clamp(u, 0.02, 0.98), Mth.clamp(v, 0.02, 0.98), w, h, d);
                ang += (i % 2 == 0 ? 1 : -1) * (0.6 + r.nextDouble() * 0.9);   // the zigzag
                double step = 0.08 + r.nextDouble() * 0.12;
                u += Math.cos(ang) * step;
                v += Math.sin(ang) * step;
            }
            out.add(pts);
        }
        return out;
    }

    private static Vec3 onFace(int face, double u, double v, double w, double h, double d) {
        double e = 0.01;   // just off the surface
        return switch (face) {
            case 0 -> new Vec3(u * w, v * h, -e);
            case 1 -> new Vec3(u * w, v * h, d + e);
            case 2 -> new Vec3(-e, v * h, u * d);
            case 3 -> new Vec3(w + e, v * h, u * d);
            case 4 -> new Vec3(u * w, h + e, v * d);
            default -> new Vec3(u * w, -e, v * d);
        };
    }

    public static void submit(SubmitCustomGeometryEvent ev) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        Vec3 cam = ev.getLevelRenderState().cameraRenderState.pos;
        Quaternionf camRot = ev.getLevelRenderState().cameraRenderState.orientation;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        PoseStack pose = ev.getPoseStack();
        if (lineTarget != null) drawLines(ev, pose, cam, pt, mc);
        if (!TRAILS.isEmpty()) drawBubbles(ev, pose, cam, camRot, mc.level.getGameTime() + pt);
    }

    private static void drawLines(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, float pt, Minecraft mc) {
        Vec3 min;
        if (lineTarget instanceof Entity e) {
            if (e.isRemoved()) return;
            Vec3 at = e.getPosition(pt);
            min = at.add(-e.getBbWidth() / 2, 0, -e.getBbWidth() / 2);
        } else min = Vec3.atLowerCornerOf((BlockPos) lineTarget);
        Vec3 o = min.subtract(cam);
        // "hard to see in daylight", they "emit a sort of glow at night"
        BlockPos at = BlockPos.containing(min);
        int light = Math.max(mc.level.getBrightness(LightLayer.BLOCK, at), mc.level.getBrightness(LightLayer.SKY, at) - mc.level.getSkyDarken());
        float night = Mth.clamp((7 - light) / 7f, 0, 1);
        for (Vec3[] l : lines) {
            for (int i = 0; i + 1 < l.length; i++) {
                Vec3 a = o.add(l[i]), b = o.add(l[i + 1]);
                if (night > 0) VfxRenderer.line(ev, pose, VfxRenderer.GLOW, a, b, 0.12f, 0xFFB8D8FF, 0.35f * night);
                VfxRenderer.line(ev, pose, VfxRenderer.SOFT, a, b, 0.035f, 0xFF06060C, 0.95f);
            }
        }
    }

    private static void drawBubbles(SubmitCustomGeometryEvent ev, PoseStack pose, Vec3 cam, Quaternionf camRot, float now) {
        float span = TRAIL_SECONDS * 20f;
        for (Map.Entry<Integer, ArrayDeque<Sample>> en : TRAILS.entrySet()) {
            for (Sample s : en.getValue()) {
                float age = (now - s.time()) / span;   // 0 new .. 1 a minute old
                if (age >= 1) continue;
                float wob = (float) Math.sin(s.time() * 0.7 + en.getKey()) * 0.08f;
                Vec3 p = s.pos().add(wob, age * 0.6, -wob).subtract(cam);
                pose.pushPose();
                pose.translate(p.x, p.y, p.z);
                pose.rotate(camRot);
                float r = 0.09f + 0.05f * (float) Math.abs(Math.sin(s.time() * 1.3));
                VfxRenderer.ring2d(ev, pose, VfxRenderer.SOFT, r, 0.02f, 12, 0xFFD8F0E8, 0.7f * (1 - age));
                VfxRenderer.dot2d(ev, pose, VfxRenderer.GLOW, -r * 0.35f, r * 0.35f, r * 0.3f, 0xFFFFFFFF, 0.5f * (1 - age));
                pose.popPose();
            }
        }
    }
}
