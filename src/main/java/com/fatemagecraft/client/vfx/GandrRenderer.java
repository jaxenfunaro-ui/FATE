package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magecraft.craft.GandrEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;

/**
 * Gandr bolt: the spinning 3D orb model (gandr_orb item, built in Blockbench), a pulsing crimson
 * halo, and a tapering curse trail through the bolt's recent positions. All full-bright.
 */
public class GandrRenderer extends EntityRenderer<GandrEntity, GandrRenderer.State> {
    private static final RenderType HALO = RenderTypes.entityTranslucentEmissive(
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/vfx/glow.png"));
    private static final RenderType TRAIL = RenderTypes.entityTranslucentEmissive(
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/vfx/gandr_trail.png"));
    /** Canon Gandr is "a hazy black orb": a dark crimson haze, not a bright glow. */
    private static final int CRIMSON = 0xFF6A0C1C;

    public static class State extends EntityRenderState {
        public final ItemStackRenderState orb = new ItemStackRenderState();
        /** Trail points relative to the bolt, newest first. */
        public final List<Vec3> trail = new ArrayList<>();
        public Vec3 cameraRelative = Vec3.ZERO;
    }

    private final ItemModelResolver items;

    public GandrRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
    }

    @Override
    protected int getBlockLightLevel(GandrEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GandrEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        items.updateForNonLiving(state.orb, entity.getItem(), ItemDisplayContext.GROUND, entity);
        Vec3 here = entity.getPosition(partialTicks);
        state.trail.clear();
        for (Vec3 p : entity.trail()) state.trail.add(p.subtract(here));
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        Vec3 camRel = camera.pos.subtract(state.x, state.y, state.z);
        float t = state.ageInTicks;
        // The bolt leaves from the caster's eye: fade its glow in over the first ~3 blocks so it
        // doesn't flood the caster's own view.
        float near = Mth.clamp(((float) camRel.length() - 0.8f) / 2.5f, 0f, 1f);

        // Halo: a camera-facing glow, breathing.
        pose.pushPose();
        pose.rotate(camera.orientation);
        float r = 0.42f + 0.06f * Mth.sin(t * 0.9f);
        collector.submitCustomGeometry(pose, HALO, (p, b) -> {
            vertex(b, p, -r, -r, 0, 0, 1, CRIMSON, 0.9f * near);
            vertex(b, p, r, -r, 0, 1, 1, CRIMSON, 0.9f * near);
            vertex(b, p, r, r, 0, 1, 0, CRIMSON, 0.9f * near);
            vertex(b, p, -r, r, 0, 0, 0, CRIMSON, 0.9f * near);
        });
        pose.popPose();

        // The orb itself: the 3D model, tumbling.
        pose.pushPose();
        pose.rotate(new Quaternionf().rotateY(t * 0.35f).rotateX(t * 0.22f));
        pose.scale(0.55f, 0.55f, 0.55f);
        state.orb.submit(pose, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();

        // Trail: a camera-facing ribbon that narrows and fades with age.
        List<Vec3> pts = new ArrayList<>();
        pts.add(Vec3.ZERO);
        pts.addAll(state.trail);
        if (pts.size() >= 2) {
            collector.submitCustomGeometry(pose, TRAIL, (p, b) -> {
                for (int i = 0; i < pts.size() - 1; i++) {
                    Vec3 a = pts.get(i), c = pts.get(i + 1);
                    float w0 = 0.22f * (1f - i / (float) pts.size()), w1 = 0.22f * (1f - (i + 1) / (float) pts.size());
                    float a0 = near * (1f - i / (float) pts.size()), a1 = near * (1f - (i + 1) / (float) pts.size());
                    Vec3 d = c.subtract(a);
                    if (d.lengthSqr() < 1e-6) continue;
                    Vec3 side = d.cross(a.subtract(camRel)).normalize();
                    float u0 = i / (float) (pts.size() - 1), u1 = (i + 1) / (float) (pts.size() - 1);
                    Vec3 l0 = a.add(side.scale(w0)), r0 = a.subtract(side.scale(w0));
                    Vec3 l1 = c.add(side.scale(w1)), r1 = c.subtract(side.scale(w1));
                    vertex(b, p, l0, u0, 0, a0); vertex(b, p, r0, u0, 1, a0); vertex(b, p, r1, u1, 1, a1); vertex(b, p, l1, u1, 0, a1);
                    vertex(b, p, l1, u1, 0, a1); vertex(b, p, r1, u1, 1, a1); vertex(b, p, r0, u0, 1, a0); vertex(b, p, l0, u0, 0, a0);
                }
            });
        }
        super.submit(state, pose, collector, camera);
    }

    private static void vertex(VertexConsumer b, PoseStack.Pose p, Vec3 v, float u, float vv, float alpha) {
        vertex(b, p, (float) v.x, (float) v.y, (float) v.z, u, vv, 0xFFFFFFFF, alpha);
    }

    private static void vertex(VertexConsumer b, PoseStack.Pose p, float x, float y, float z, float u, float v, int argb, float alpha) {
        b.addVertex(p, x, y, z)
                .setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, Mth.clamp((int) (255 * alpha), 0, 255))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(p, 0f, 1f, 0f);
    }
}
