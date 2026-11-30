package com.fatemagecraft.client;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.projection.RhoAiasEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * Rho Aias: magenta petals of light in a flower round a white-hot heart, after the TYPE-MOON
 * wiki's art (four petals open as an X, seven as a full flower). Broken petals are gone. Full-bright.
 */
public class RhoAiasRenderer extends EntityRenderer<RhoAiasEntity, RhoAiasRenderer.State> {
    private static final RenderType PETAL = RenderTypes.entityTranslucentEmissive(
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/vfx/rho_aias_petal.png"));
    private static final RenderType GLOW = RenderTypes.entityTranslucentEmissive(
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/vfx/glow.png"));

    public static class State extends EntityRenderState {
        public int petals, max;
        public float yaw, pitch;
    }

    public RhoAiasRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override protected int getBlockLightLevel(RhoAiasEntity entity, BlockPos pos) { return 15; }
    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(RhoAiasEntity e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.petals = e.petals();
        s.max = Math.max(1, e.maxPetals());
        s.yaw = e.getViewYRot(partial);
        s.pitch = e.getViewXRot(partial);
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float dist = (float) camera.pos.distanceTo(new net.minecraft.world.phys.Vec3(s.x, s.y, s.z));
        float seen = dist < 3f ? 0.5f : 0.9f;          // the caster still sees through their own shield
        float t = s.ageInTicks;
        float open = Mth.clamp(t / 6f, 0.15f, 1f);     // the flower unfolds
        float pulse = 0.92f + 0.08f * Mth.sin(t * 0.4f);

        pose.pushPose();
        pose.rotate(new Quaternionf().rotateY(-s.yaw * Mth.DEG_TO_RAD).rotateX(s.pitch * Mth.DEG_TO_RAD));
        float len = (float) RhoAiasEntity.RADIUS * 1.05f * open, wid = len * 0.65f;
        float turn = s.max == 4 ? Mth.PI / 4 : Mth.PI / 2;
        collector.submitCustomGeometry(pose, PETAL, (p, b) -> {
            for (int i = 0; i < s.petals; i++) {
                float a = turn + i * Mth.TWO_PI / s.max;
                float dx = Mth.cos(a), dy = Mth.sin(a), px = -dy * wid / 2, py = dx * wid / 2;
                float z = -0.004f * i;
                quad(b, p, -px, -py, z, px, py, z, dx * len + px, dy * len + py, z, dx * len - px, dy * len - py, z, seen * pulse);
            }
        });
        float g = 0.9f * open;
        collector.submitCustomGeometry(pose, GLOW, (p, b) ->
                quad(b, p, -g, -g, 0.01f, g, -g, 0.01f, g, g, 0.01f, -g, g, 0.01f, Math.min(1f, seen * 1.3f)));
        pose.popPose();
        super.submit(s, pose, collector, camera);
    }

    /** Two-sided quad: corners 0,1 at v = 1 (the root), 2,3 at v = 0 (the tip). */
    private static void quad(VertexConsumer b, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3, float alpha) {
        v(b, p, x0, y0, z0, 0, 1, alpha); v(b, p, x1, y1, z1, 1, 1, alpha); v(b, p, x2, y2, z2, 1, 0, alpha); v(b, p, x3, y3, z3, 0, 0, alpha);
        v(b, p, x3, y3, z3, 0, 0, alpha); v(b, p, x2, y2, z2, 1, 0, alpha); v(b, p, x1, y1, z1, 1, 1, alpha); v(b, p, x0, y0, z0, 0, 1, alpha);
    }

    private static void v(VertexConsumer b, PoseStack.Pose p, float x, float y, float z, float u, float vv, float alpha) {
        b.addVertex(p, x, y, z)
                .setColor(255, 255, 255, Mth.clamp((int) (255 * alpha), 0, 255))
                .setUv(u, vv)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(p, 0f, 0f, 1f);
    }
}
