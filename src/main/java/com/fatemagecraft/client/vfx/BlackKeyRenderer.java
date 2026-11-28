package com.fatemagecraft.client.vfx;

import com.fatemagecraft.mysticcode.BlackKeyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A thrown Black Key flies point-first: the 3D blade model (built in Blockbench, authored on the
 * sprite diagonal) is turned so its blade axis follows the entity's velocity.
 */
public class BlackKeyRenderer extends EntityRenderer<BlackKeyEntity, BlackKeyRenderer.State> {
    /** Direction the blade points in model space: +Y turned -45 degrees about Z. */
    private static final Vector3f BLADE_AXIS = new Vector3f(1, 1, 0).normalize();

    public static class State extends EntityRenderState {
        public final ItemStackRenderState item = new ItemStackRenderState();
        public Vec3 direction = new Vec3(0, 0, 1);
    }

    private final ItemModelResolver items;

    public BlackKeyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BlackKeyEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        items.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.NONE, entity);
        Vec3 v = entity.getDeltaMovement();
        state.direction = v.lengthSqr() > 1e-6 ? v.normalize() : state.direction;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        Vec3 d = state.direction;
        pose.rotate(new Quaternionf().rotationTo(BLADE_AXIS, new Vector3f((float) d.x, (float) d.y, (float) d.z)));
        pose.scale(0.9f, 0.9f, 0.9f);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, collector, camera);
    }
}
