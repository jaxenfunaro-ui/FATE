package com.fatemagecraft.client.vfx;

import com.fatemagecraft.familiar.FamiliarEntity;
import com.fatemagecraft.familiar.FamiliarKind;
import com.fatemagecraft.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws familiars from their Blockbench part models (items {@code familiar_model} selected by custom
 * model data, one model per part, each authored with its joint at the model centre), posing the parts
 * in code: wings beat, the worm writhes, Trimmau walks.
 */
public class FamiliarRenderer extends EntityRenderer<FamiliarEntity, FamiliarRenderer.State> {
    public static class State extends EntityRenderState {
        public FamiliarKind kind = FamiliarKind.AMETHYST_OWL;
        public float yaw, age, walkPos, walkSpeed, speed;
        public boolean worn;
        public final Map<String, ItemStackRenderState> parts = new HashMap<>();
    }

    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    private static ItemStack stack(String part) {
        return STACKS.computeIfAbsent(part, p -> {
            ItemStack s = new ItemStack(ModItems.FAMILIAR_MODEL.get());
            s.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(p), List.of()));
            return s;
        });
    }

    /** Part names per kind; birds are body + two wings, the worm one body, Trimmau six limbs. */
    static List<String> partsOf(FamiliarKind kind) {
        String k = kind.id();
        return switch (kind) {
            case CREST_WORM -> List.of(k + "_body");
            case TRIMMAU -> List.of(k + "_head", k + "_torso", k + "_arm_r", k + "_arm_l", k + "_leg_r", k + "_leg_l");
            default -> List.of(k + "_body", k + "_wing_r", k + "_wing_l");
        };
    }

    private final ItemModelResolver items;

    public FamiliarRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.25f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FamiliarEntity e, State s, float pt) {
        super.extractRenderState(e, s, pt);
        s.kind = e.kind();
        s.yaw = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
        s.age = e.tickCount + pt;
        s.walkPos = e.walkAnimation.position(pt);
        s.walkSpeed = e.walkAnimation.speed(pt);
        s.speed = (float) e.getDeltaMovement().length();
        s.worn = e.isWorn();
        for (String part : partsOf(s.kind)) {
            items.updateForNonLiving(s.parts.computeIfAbsent(part, p -> new ItemStackRenderState()), stack(part), ItemDisplayContext.NONE, e);
        }
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.worn) return; // worn as armour, unseen
        pose.pushPose();
        pose.rotate(Axis.YP.rotationDegrees(-s.yaw));
        switch (s.kind) {
            case CREST_WORM -> worm(s, pose, collector);
            case TRIMMAU -> humanoid(s, pose, collector);
            default -> bird(s, pose, collector);
        }
        pose.popPose();
        super.submit(s, pose, collector, camera);
    }

    private void part(State s, String name, PoseStack pose, SubmitNodeCollector c) {
        ItemStackRenderState r = s.parts.get(s.kind.id() + "_" + name);
        if (r != null) r.submit(pose, c, s.lightCoords, OverlayTexture.NO_OVERLAY, s.outlineColor);
    }

    /**
     * Shoulder offset and height (blocks) and overall scale, measured from the Blockbench models: the
     * birds stand with their feet at model y = 0, so the body part always sits half a block up.
     */
    private static float[] birdLayout(FamiliarKind k) {
        float u = 1 / 16f;
        return switch (k) {
            case AMETHYST_OWL -> new float[]{0.5f, 3.0f * u, 7.0f * u, 1f};
            case JADE_BIRD -> new float[]{0.5f, 2.0f * u, 4.5f * u, 1f};
            case STORCH_RITTER -> new float[]{0.5f, 2.5f * u, 11.0f * u, 1f};
            case ZAHRE -> new float[]{0.5f, 2.1f * u, 9.3f * u, 1f};
            case WIRE_EAGLE -> new float[]{0.5f, 3.0f * u, 7.0f * u, 1.6f};
            default -> new float[]{0.5f, 3f * u, 6f * u, 1f};
        };
    }

    private void bird(State s, PoseStack pose, SubmitNodeCollector c) {
        float[] l = birdLayout(s.kind);
        float beat = s.kind == FamiliarKind.WIRE_EAGLE ? 0.35f : 0.75f;
        float flap = Mth.sin(s.age * beat) * (s.speed > 0.05f ? 40f : 22f);
        float bob = Mth.sin(s.age * beat + 1.2f) * 0.04f;
        pose.scale(l[3], l[3], l[3]);
        pose.pushPose();
        pose.translate(0, l[0] + bob, 0);
        part(s, "body", pose, c);
        pose.popPose();
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * l[1], l[2] + bob, 0);
            pose.rotate(Axis.ZP.rotationDegrees(side * flap));
            part(s, side > 0 ? "wing_r" : "wing_l", pose, c);
            pose.popPose();
        }
    }

    private void worm(State s, PoseStack pose, SubmitNodeCollector c) {
        float w = Mth.sin(s.age * 0.5f);
        pose.translate(0, 0.5f, 0); // the worm's model lies on y = 0
        pose.rotate(Axis.YP.rotationDegrees(w * 12f));
        pose.scale(1f - 0.08f * w, 1f, 1f + 0.12f * w);
        part(s, "body", pose, c);
    }

    private void humanoid(State s, PoseStack pose, SubmitNodeCollector c) {
        float u = 1 / 16f;
        float swing = Mth.cos(s.walkPos * 0.6662f) * 1.1f * Math.min(1f, s.walkSpeed) * 57.3f * 0.5f;
        pose.scale(0.9f, 0.9f, 0.9f);
        // legs from the hips (12 px)
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * 2 * u, 12 * u, 0);
            pose.rotate(Axis.XP.rotationDegrees(side * swing));
            part(s, side > 0 ? "leg_r" : "leg_l", pose, c);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(0, 12 * u, 0);
        part(s, "torso", pose, c);
        pose.popPose();
        // arms from the shoulders (22 px), hands folded before her as in her portraits when still
        float rest = s.walkSpeed < 0.05f ? -18f : 0f;
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * 5.5f * u, 22 * u, 0);
            pose.rotate(Axis.XP.rotationDegrees(rest - side * swing));
            part(s, side > 0 ? "arm_r" : "arm_l", pose, c);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(0, 24 * u, 0);
        part(s, "head", pose, c);
        pose.popPose();
    }
}
