package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagusBalance;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.circuit.CircuitController;
import com.fatemagecraft.magus.circuit.CircuitPattern;
import com.fatemagecraft.registry.ModAttachments;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.neoforge.client.event.RenderArmEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Your Magic Circuits glowing along your bare arm in first person, in place of a heat bar. The
 * traces are your own seeded {@link CircuitPattern}: white-hot cores over a bloom in the circuit
 * colour, blended additively (the charged-creeper pipeline) so they add light to the skin rather
 * than tint it. They brighten as the chant builds and heat rises, shift through gold to red-orange
 * (via {@link CircuitController#circuitColor}), and flicker when the circuits overheat. They are
 * drawn after the skin on a slightly inflated copy of the arm at {@link CircuitPattern#RES}× the
 * skin's pixel density, so the traces stay thin.
 */
public final class CircuitArmGlow {
    private CircuitArmGlow() {}

    /** Lift off the skin, in high-resolution units (0.3 / RES ≈ 0.04 skin pixels). */
    private static final CubeDeformation LIFT = new CubeDeformation(0.3f);
    /** Arm cubes at RES× density, indexed [slim][left]. */
    private static final ModelPart[][] ARMS = new ModelPart[2][2];
    // shortcut: textures for old stat combinations are never freed; fine while circuit stats change rarely.
    private static final Map<String, RenderType[]> LAYERS = new HashMap<>();
    private static int uploads;

    public static void onRenderArm(RenderArmEvent e) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        var avatar = e.getPlayerRenderState().avatarRenderState;
        if (player == null || avatar == null) return;
        MagusData d = ModAttachments.get(player);
        if (!d.isAwakened() || !d.circuitsActive()) return;

        // Draw the vanilla arm ourselves first: what is submitted later draws on top, and the skin
        // would otherwise cover the traces. This also leaves the arm part in its first-person pose.
        e.setCanceled(true);
        boolean right = e.getArm() == HumanoidArm.RIGHT;
        AvatarRenderer<?> renderer = mc.getEntityRenderDispatcher().getRenderer(avatar);
        if (right) renderer.renderRightHand(e.getPoseStack(), e.getSubmitNodeCollector(), e.getLightCoords(), e.getSkinTexture(), e.hasSleeve());
        else renderer.renderLeftHand(e.getPoseStack(), e.getSubmitNodeCollector(), e.getLightCoords(), e.getSkinTexture(), e.hasSleeve());

        boolean isSlim = avatar.skin.model() == PlayerModelType.SLIM;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        e.getArmPart().translateAndRotate(pose);
        pose.scale(1f / CircuitPattern.RES, 1f / CircuitPattern.RES, 1f / CircuitPattern.RES);
        // Bloom in the circuit colour, then the white-hot cores, like the anime.
        RenderType[] layers = layers(player.getUUID(), d, isSlim, !right);
        float bright = brightness(d);
        int color = CircuitController.circuitColor(d);
        ModelPart part = arm(isSlim, !right);
        // A deep shade under the bloom first: on bright skin, added light alone washes out to white.
        e.getSubmitNodeCollector().submitModelPart(part, pose, layers[2], LightCoordsUtil.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, null, ARGB.color(Math.round(200 * bright), ARGB.scaleRGB(color, 0.25f)));
        e.getSubmitNodeCollector().submitModelPart(part, pose, layers[1], LightCoordsUtil.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, null, ARGB.scaleRGB(0xFF000000 | color, bright * 0.6f));
        e.getSubmitNodeCollector().submitModelPart(part, pose, layers[0], LightCoordsUtil.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, null, ARGB.scaleRGB(0xFF000000 | ARGB.srgbLerp(0.3f, color, 0xFFFFFF), bright * 0.85f));
        pose.popPose();
    }

    /** 0..1: how much light the circuits add. */
    static float brightness(MagusData d) {
        float t = System.currentTimeMillis() / 1000f;
        float heat = Mth.clamp(d.circuitHeat() / MagusBalance.HEAT_OVERHEAT, 0, 1);
        float chant = d.isChanting() ? d.ariaProgress() / (float) Math.max(1, d.ariaRequired()) : 0;
        float bright = 0.7f + 0.25f * chant + 0.1f * heat + 0.05f * Mth.sin(t * 3f);
        if (d.isOverheating()) bright *= 0.55f + 0.45f * Math.abs(Mth.sin(t * 17f)); // ragged flicker
        return Mth.clamp(bright, 0.15f, 1f);
    }

    /** The vanilla arm box (PlayerModel) scaled by RES, so its box UV has RES× the texels. */
    private static ModelPart arm(boolean isSlim, boolean left) {
        int si = isSlim ? 1 : 0, li = left ? 1 : 0;
        if (ARMS[si][li] == null) {
            int res = CircuitPattern.RES;
            float x0 = left ? -1 : (isSlim ? -2 : -3);
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("arm", CubeListBuilder.create().texOffs(0, 0).addBox(x0 * res, -2 * res, -2 * res,
                    CircuitPattern.width(isSlim), CircuitPattern.LENGTH, CircuitPattern.DEPTH, LIFT), PartPose.ZERO);
            ARMS[si][li] = LayerDefinition.create(mesh, CircuitPattern.SIZE, CircuitPattern.SIZE).bakeRoot().getChild("arm");
        }
        return ARMS[si][li];
    }

    /** [cores, bloom, shade] for this magus's arm, built once per circuit stats. */
    private static RenderType[] layers(UUID id, MagusData d, boolean isSlim, boolean left) {
        int q = Math.round(d.circuitQuality() * 20);
        String key = id + "/" + d.circuitQuantity() + "/" + q + "/" + isSlim + "/" + left;
        return LAYERS.computeIfAbsent(key, k -> {
            long seed = (id.getMostSignificantBits() ^ id.getLeastSignificantBits()) * 31 + (left ? 1 : 0);
            int[] core = CircuitPattern.paint(seed, d.circuitQuantity(), q / 20f, isSlim);
            Identifier bloom = upload(CircuitPattern.glow(core, isSlim));
            return new RenderType[]{RenderTypes.energySwirl(upload(core), 0, 0), RenderTypes.energySwirl(bloom, 0, 0),
                    RenderTypes.entityTranslucentEmissive(bloom)};
        });
    }

    /**
     * Each texel's strength goes into both its colour (additive blending ignores alpha) and its
     * alpha (the translucent shade pass uses it).
     */
    private static Identifier upload(int[] px) {
        NativeImage img = new NativeImage(CircuitPattern.SIZE, CircuitPattern.SIZE, true);
        for (int y = 0; y < CircuitPattern.SIZE; y++) {
            for (int x = 0; x < CircuitPattern.SIZE; x++) {
                int a = px[y * CircuitPattern.SIZE + x] >>> 24;
                img.setPixel(x, y, ARGB.color(a, a, a, a));
            }
        }
        Identifier loc = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "dynamic/circuits_" + uploads++);
        Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(loc::toString, img));
        return loc;
    }
}
