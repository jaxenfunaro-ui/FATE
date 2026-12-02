package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.magus.MagusData;
import com.fatemagecraft.magus.circuit.CircuitController;
import com.fatemagecraft.magus.circuit.CircuitLook;
import com.fatemagecraft.magus.circuit.CircuitPattern;
import com.fatemagecraft.registry.ModAttachments;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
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

    /** Lift off the skin, in high-resolution units: about 0.04 skin pixels. */
    private static final float LIFT = 0.04f * CircuitPattern.RES;
    /** The four side faces, the only ones the traces run on. */
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    /**
     * The player model's boxes, in skin pixels relative to each part's pivot (PlayerModel), and a
     * salt so each part of one magus gets its own traces. The arms keep salts 0 and 1, the seeds
     * they had before the rest of the body lit up.
     */
    public enum Part {
        RIGHT_ARM(-3, -2, 4, 0), LEFT_ARM(-1, -2, 4, 1), BODY(-4, 0, 8, 2), RIGHT_LEG(-2, 0, 4, 3), LEFT_LEG(-2, 0, 4, 4);

        final int x0, y0, width, salt;

        Part(int x0, int y0, int width, int salt) {
            this.x0 = x0; this.y0 = y0; this.width = width; this.salt = salt;
        }

        /** Slim (Alex) arms are 3 wide; the right one starts a pixel further in. */
        int width(boolean slim) {
            return (slim && isArm() ? width - 1 : width) * CircuitPattern.RES;
        }

        float x0(boolean slim) {
            return slim && this == RIGHT_ARM ? x0 + 1 : x0;
        }

        boolean isArm() {
            return this == RIGHT_ARM || this == LEFT_ARM;
        }
    }

    /** One side face of each body-part cube at RES× density, indexed [slim][part][side]. */
    private static final ModelPart[][][] PARTS = new ModelPart[2][Part.values().length][SIDES.length];
    /** Marks a part this magus has no circuits in. */
    private static final RenderType[] NONE = new RenderType[0];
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

        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        e.getArmPart().translateAndRotate(pose);
        submitPart(e.getSubmitNodeCollector(), pose, player.getUUID(), CircuitLook.of(d), avatar.skin.model() == PlayerModelType.SLIM,
                right ? Part.RIGHT_ARM : Part.LEFT_ARM);
        pose.popPose();
    }

    /**
     * One body part's circuits, with {@code pose} already at that model part (the first-person arm,
     * or the third-person {@link CircuitBodyLayer}). Bloom in the circuit colour, then the white-hot
     * cores, like the anime.
     */
    static void submitPart(SubmitNodeCollector out, PoseStack pose, UUID id, CircuitLook look, boolean isSlim, Part which) {
        RenderType[] layers = layers(id, look, isSlim, which);
        if (layers == NONE) return;   // no circuits run through this part
        // Submitted at order 1, after the body at order 0. At the same order the glow could draw
        // first, and its depth would then cut holes in the skin where the traces are.
        var after = out.order(1);
        pose.pushPose();
        pose.scale(1f / CircuitPattern.RES, 1f / CircuitPattern.RES, 1f / CircuitPattern.RES);
        float bright = brightness(look);
        int color = CircuitController.circuitColor(look.heat());
        int w = which.width(isSlim), res = CircuitPattern.RES;
        float flow = System.currentTimeMillis() % 100_000 / 1000f * CircuitPattern.FLOW_FRAMES * 1.2f;   // 1.2 pulses a second
        int flowFrame = (int) flow % CircuitPattern.FLOW_FRAMES;
        float flowFade = flow - (int) flow;
        Vector3f centre = new Vector3f(which.x0(isSlim) * res + w / 2f, which.y0 * res + CircuitPattern.LENGTH / 2f, 0);
        for (int i = 0; i < SIDES.length; i++) {
            // Only faces turned toward the camera (at the pose's origin): the blend pipelines draw
            // both sides and the skin does not hide them, so far faces would show through the body.
            Direction dir = SIDES[i];
            float half = dir.getAxis() == Direction.Axis.X ? w / 2f : CircuitPattern.DEPTH / 2f;
            Vector3f n = new Vector3f(dir.getStepX(), dir.getStepY(), dir.getStepZ());
            Vector3f at = pose.last().pose().transformPosition(new Vector3f(n).mul(half).add(centre));
            if (pose.last().normal().transform(new Vector3f(n)).dot(at) >= 0) continue;
            pose.pushPose();
            pose.translate(n.x * LIFT, n.y * LIFT, n.z * LIFT);   // a hair off the skin, so it never depth-fights
            ModelPart face = part(isSlim, which, i);
            // A deep shade under the bloom first: on bright skin, added light alone washes out to white.
            after.submitModelPart(face, pose, layers[2], LightCoordsUtil.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, null, ARGB.color(Math.round(200 * bright), ARGB.scaleRGB(color, 0.25f)));
            after.submitModelPart(face, pose, layers[1], LightCoordsUtil.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, null, ARGB.scaleRGB(0xFF000000 | color, bright * 0.6f));
            after.submitModelPart(face, pose, layers[0], LightCoordsUtil.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, null, ARGB.scaleRGB(0xFF000000 | ARGB.srgbLerp(0.3f, color, 0xFFFFFF), bright * 0.85f));
            // Prana running down the traces: two neighbouring flow frames cross-faded (additive, so
            // the fade is exact). It runs faster and brighter while chanting.
            for (int f = 0; f < 2; f++) {
                float weight = (f == 0 ? 1 - flowFade : flowFade) * bright * (0.55f + 0.45f * look.chant());
                after.submitModelPart(face, pose, layers[3 + (flowFrame + f) % CircuitPattern.FLOW_FRAMES], LightCoordsUtil.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, null, ARGB.scaleRGB(0xFF000000 | ARGB.srgbLerp(0.6f, color, 0xFFFFFF), weight));
            }
            pose.popPose();
        }
        pose.popPose();
    }

    /** 0..1: how much light the circuits add. */
    static float brightness(CircuitLook look) {
        float t = System.currentTimeMillis() % 1_000_000L / 1000f;   // keep it small: a float of epoch millis steps every ~131 s
        float bright = 0.7f + 0.25f * look.chant() + 0.1f * look.heat() + 0.05f * Mth.sin(t * 3f);
        if (look.overheating()) bright *= 0.55f + 0.45f * Math.abs(Mth.sin(t * 17f)); // ragged flicker
        return Mth.clamp(bright, 0.15f, 1f);
    }

    /**
     * One side face of the vanilla box for a part (PlayerModel) scaled by RES, so its box UV has
     * RES× the texels.
     */
    private static ModelPart part(boolean isSlim, Part which, int side) {
        ModelPart[] faces = PARTS[isSlim ? 1 : 0][which.ordinal()];
        if (faces[side] == null) {
            int res = CircuitPattern.RES, w = which.width(isSlim);
            MeshDefinition mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("part", CubeListBuilder.create().texOffs(0, 0).addBox(which.x0(isSlim) * res, which.y0 * res, -2 * res,
                    w, CircuitPattern.LENGTH, CircuitPattern.DEPTH, java.util.Set.of(SIDES[side])), PartPose.ZERO);
            faces[side] = LayerDefinition.create(mesh, CircuitPattern.texWidth(w), CircuitPattern.SIZE).bakeRoot().getChild("part");
        }
        return faces[side];
    }

    private static long seed(UUID id) {
        return id.getMostSignificantBits() ^ id.getLeastSignificantBits();
    }

    /**
     * The side-strip columns where this part's trunks start, or null when this magus has no
     * circuits there ({@link CircuitPattern#regions}). The torso can carry them on the chest (its
     * front face), the back, or both.
     */
    private static int @org.jspecify.annotations.Nullable [] faces(UUID id, CircuitLook look, boolean isSlim, Part which) {
        boolean[] lit = CircuitPattern.regions(seed(id), look.circuits());
        int w = which.width(isSlim), around = CircuitPattern.around(w), d = CircuitPattern.DEPTH;
        boolean on = switch (which) {
            case RIGHT_ARM -> lit[CircuitPattern.RIGHT_ARM];
            case LEFT_ARM -> lit[CircuitPattern.LEFT_ARM];
            case RIGHT_LEG -> lit[CircuitPattern.RIGHT_LEG];
            case LEFT_LEG -> lit[CircuitPattern.LEFT_LEG];
            case BODY -> lit[CircuitPattern.CHEST] || lit[CircuitPattern.BACK];
        };
        if (!on) return null;
        if (which != Part.BODY || (lit[CircuitPattern.CHEST] && lit[CircuitPattern.BACK])) return new int[]{0, around};
        // Box UV side strip: right side, front, left side, back.
        return lit[CircuitPattern.CHEST] ? new int[]{d, d + w} : new int[]{2 * d + w, around};
    }

    /**
     * The cores for one part, or null if this magus has none there. A leg under a lit torso picks up
     * the torso's traces where they reach the hip, so they flow on down the leg.
     */
    private static int @org.jspecify.annotations.Nullable [] core(UUID id, CircuitLook look, boolean isSlim, Part which) {
        int[] range = faces(id, look, isSlim, which);
        if (range == null) return null;
        long seed = seed(id) * 31 + which.salt;
        float quality = Math.round(look.quality() * 20) / 20f;
        int w = which.width(isSlim);
        if (which == Part.RIGHT_LEG || which == Part.LEFT_LEG) {
            int[] torso = core(id, look, isSlim, Part.BODY);
            int[] starts = torso == null ? null : CircuitPattern.legStarts(torso, which == Part.LEFT_LEG);
            return CircuitPattern.paint(seed, look.circuits(), quality, w, starts);
        }
        return CircuitPattern.paint(seed, look.circuits(), quality, w, range[0], range[1], null, shoulders(id, look, isSlim, which));
    }

    /**
     * Shoulder lines: where both the torso (on its front or back) and an arm carry circuits, one
     * line crosses from the torso's edge to the arm's at the same height, so the network flows
     * from body to arm.
     */
    private static java.util.List<CircuitPattern.Port> shoulders(UUID id, CircuitLook look, boolean isSlim, Part which) {
        boolean[] lit = CircuitPattern.regions(seed(id), look.circuits());
        java.util.List<CircuitPattern.Port> ports = new java.util.ArrayList<>();
        for (boolean back : new boolean[]{false, true}) {
            if (!lit[back ? CircuitPattern.BACK : CircuitPattern.CHEST]) continue;
            for (boolean left : new boolean[]{false, true}) {
                if (!lit[left ? CircuitPattern.LEFT_ARM : CircuitPattern.RIGHT_ARM]) continue;
                int row = CircuitPattern.shoulderRow(seed(id), left, back);
                if (which == Part.BODY) ports.add(CircuitPattern.torsoPort(row, left, back));
                else if (which == (left ? Part.LEFT_ARM : Part.RIGHT_ARM)) ports.add(CircuitPattern.armPort(row, left, back, which.width(isSlim)));
            }
        }
        return ports;
    }

    /** [cores, bloom, shade, then the flow frames] for this magus's body part, built once per circuit stats; {@link #NONE} if it has none. */
    private static RenderType[] layers(UUID id, CircuitLook look, boolean isSlim, Part which) {
        int q = Math.round(look.quality() * 20);
        String key = id + "/" + look.circuits() + "/" + q + "/" + isSlim + "/" + which;
        return LAYERS.computeIfAbsent(key, k -> {
            int[] core = core(id, look, isSlim, which);
            if (core == null) return NONE;
            int w = which.width(isSlim);
            Identifier bloom = upload(CircuitPattern.glow(core, w), CircuitPattern.texWidth(w));
            RenderType[] out = new RenderType[3 + CircuitPattern.FLOW_FRAMES];
            out[0] = RenderTypes.energySwirl(upload(core, CircuitPattern.texWidth(w)), 0, 0);
            out[1] = RenderTypes.energySwirl(bloom, 0, 0);
            out[2] = RenderTypes.entityTranslucentEmissive(bloom);
            for (int f = 0; f < CircuitPattern.FLOW_FRAMES; f++) {
                // Each bead with a soft halo of its own.
                int[] bead = CircuitPattern.flow(core, w, f), halo = CircuitPattern.glow(bead, w);
                for (int i = 0; i < bead.length; i++) bead[i] = Math.min(255, (bead[i] >>> 24) + (halo[i] >>> 24) / 2) << 24;
                out[3 + f] = RenderTypes.energySwirl(upload(bead, CircuitPattern.texWidth(w)), 0, 0);
            }
            return out;
        });
    }

    /**
     * Each texel's strength goes into both its colour (additive blending ignores alpha) and its
     * alpha (the translucent shade pass uses it).
     */
    private static Identifier upload(int[] px, int width) {
        NativeImage img = new NativeImage(width, CircuitPattern.SIZE, true);
        for (int y = 0; y < CircuitPattern.SIZE; y++) {
            for (int x = 0; x < width; x++) {
                int a = px[y * width + x] >>> 24;
                img.setPixel(x, y, ARGB.color(a, a, a, a));
            }
        }
        Identifier loc = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "dynamic/circuits_" + uploads++);
        // Smooth (linear) sampling, so the fine traces read as clean lines rather than texel steps.
        Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(loc::toString, img) {
            {
                sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getSampler(
                        com.mojang.renderpearl.api.textures.AddressMode.CLAMP_TO_EDGE, com.mojang.renderpearl.api.textures.AddressMode.CLAMP_TO_EDGE,
                        com.mojang.renderpearl.api.textures.FilterMode.LINEAR, com.mojang.renderpearl.api.textures.FilterMode.LINEAR, false);
            }
        });
        return loc;
    }
}
