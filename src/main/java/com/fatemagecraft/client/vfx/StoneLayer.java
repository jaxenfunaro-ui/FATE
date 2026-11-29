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

/**
 * Cybele's stoning on the victim's own model: stone laid over the body, thicker at every stage
 * ("his body thickens and solidifies"), from the stage the server sends ({@link VfxRenderer#stoneStage}).
 * Uses a painted stone texture (textures/entity/petrified_stone.png) across the model's UVs.
 */
public final class StoneLayer<S extends LivingEntityRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
    public static final ContextKey<Integer> STAGE = new ContextKey<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "stone_stage"));
    private static final RenderType STONE = RenderTypes.entityTranslucent(
            Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/entity/petrified_stone.png"));
    /** Matches EyeService.PETRIFY_STAGES: the last stage is stone through. */
    private static final int STAGES = 5;

    public StoneLayer(RenderLayerParent<S, M> renderer) {
        super(renderer);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, S state, float yRot, float xRot) {
        Integer stage = state.getRenderData(STAGE);
        if (stage == null || stage <= 0 || state.isInvisible) return;
        float k = Math.min(1f, stage / (float) STAGES);
        int alpha = Math.round(255 * (0.3f + 0.7f * k * k));
        out.submitModel(getParentModel(), state, pose, STONE, light, LivingEntityRenderer.getOverlayCoords(state, 0f),
                ARGB.color(alpha, 0xC8C8C8), null, state.outlineColor);
    }
}
