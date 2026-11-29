package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.context.ContextKey;
import org.jspecify.annotations.Nullable;

/**
 * Cybele's stoning on the victim's own model: stone laid over the body, thicker at every stage
 * ("his body thickens and solidifies"), from the stage the server sends ({@link VfxRenderer#stoneStage}).
 * Uses a painted stone texture (textures/entity/petrified_stone.png) across the model's UVs.
 * Models whose hat and brim are geometry that only some textures fill (villagers, zombie
 * villagers, wandering traders) get a stand-in for the stone with the hat and brim stripped
 * ({@link #hatless}), so a brim isn't turned to stone when the villager wears none.
 */
public final class StoneLayer<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
    public static final ContextKey<Integer> STAGE = new ContextKey<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "stone_stage"));
    private static final RenderType STONE = RenderTypes.entityTranslucent(
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/entity/petrified_stone.png"));
    /** Matches EyeService.PETRIFY_STAGES: the last stage is stone through. */
    private static final int STAGES = 5;

    private final @Nullable EntityModel<? super S> adult, baby;

    public StoneLayer(RenderLayerParent<S, M> renderer) {
        this(renderer, null, null);
    }

    /** With stand-in models (adult, baby) to draw the stone on instead of the renderer's own. */
    public StoneLayer(RenderLayerParent<S, M> renderer, @Nullable EntityModel<? super S> adult, @Nullable EntityModel<? super S> baby) {
        super(renderer);
        this.adult = adult;
        this.baby = baby;
    }

    /** Bakes {@code def} with every part named "hat" (and its brim) emptied, keeping the rest. */
    public static net.minecraft.client.model.geom.ModelPart hatless(net.minecraft.client.model.geom.builders.LayerDefinition def) {
        return def.apply(mesh -> { stripHat(mesh.getRoot()); return mesh; }).bakeRoot();
    }

    private static void stripHat(net.minecraft.client.model.geom.builders.PartDefinition part) {
        for (var child : part.getChildren()) {
            if (child.getKey().equals("hat")) child.getValue().clearRecursively();
            else stripHat(child.getValue());
        }
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, S state, float yRot, float xRot) {
        Integer stage = state.getRenderData(STAGE);
        if (stage == null || stage <= 0 || state.isInvisible) return;
        float k = Math.min(1f, stage / (float) STAGES);
        int alpha = Math.round(255 * (0.3f + 0.7f * k * k));
        EntityModel<? super S> stand = state.isBaby ? baby : adult;
        EntityModel<? super S> model = stand != null ? stand : getParentModel();
        // A crust a hair proud of the body (it "thickens and solidifies"), so it never depth-fights the skin.
        float mid = state.boundingBoxHeight / 2f / state.scale;
        pose.pushPose();
        pose.translate(0, 1.501f - mid, 0);   // model space runs down from the head; this is the body's middle
        pose.scale(1.02f, 1.02f, 1.02f);
        pose.translate(0, -(1.501f - mid), 0);
        out.submitModel(model, state, pose, STONE, light, LivingEntityRenderer.getOverlayCoords(state, 0f),
                ARGB.color(alpha, 0xC8C8C8), null, state.outlineColor);
        pose.popPose();
    }
}
