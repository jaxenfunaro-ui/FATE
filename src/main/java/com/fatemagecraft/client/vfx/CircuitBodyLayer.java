package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.circuit.CircuitLook;
import com.fatemagecraft.registry.ModAttachments;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;

import java.util.UUID;

/**
 * Open Magic Circuits seen from outside: the same seeded traces as your first-person arm
 * ({@link CircuitArmGlow}) on the arms, and traces of their own down the torso and legs, so other
 * players (and you, in third person) see a magus's whole body light up, heat to red and flicker
 * when overheating: canon's circuits run through the body like a second nervous system.
 * Armour and the skin's outer layer cover them, as clothes would.
 * The state comes from the synced {@link ModAttachments#CIRCUIT_LOOK}.
 */
public final class CircuitBodyLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final ContextKey<CircuitLook> LOOK = new ContextKey<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "circuit_look"));
    private static final ContextKey<UUID> ID = new ContextKey<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "circuit_owner"));

    public CircuitBodyLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    public static void extract(net.minecraft.world.entity.Avatar avatar, AvatarRenderState state) {
        CircuitLook look = avatar instanceof Player p ? p.getData(ModAttachments.CIRCUIT_LOOK) : null;
        boolean open = look != null && look.open();
        state.setRenderData(LOOK, open ? look : null);
        state.setRenderData(ID, open ? avatar.getUUID() : null);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        CircuitLook look = state.getRenderData(LOOK);
        UUID id = state.getRenderData(ID);
        if (look == null || id == null || state.isInvisible) return;
        boolean slim = state.skin.model() == PlayerModelType.SLIM;
        PlayerModel model = getParentModel();
        for (CircuitArmGlow.Part part : CircuitArmGlow.Part.values()) {
            pose.pushPose();
            model.root().translateAndRotate(pose);
            (switch (part) {
                case RIGHT_ARM -> model.rightArm;
                case LEFT_ARM -> model.leftArm;
                case BODY -> model.body;
                case RIGHT_LEG -> model.rightLeg;
                case LEFT_LEG -> model.leftLeg;
            }).translateAndRotate(pose);
            CircuitArmGlow.submitPart(out, pose, id, look, slim, part);
            pose.popPose();
        }
    }
}
