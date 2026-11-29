package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.eye.EyeState;
import com.fatemagecraft.eye.MysticEyeItem;
import com.fatemagecraft.eye.MysticEyeType;
import com.fatemagecraft.registry.ModAttachments;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.player.Player;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * Open Mystic Eyes drawn over the player's own eyes in high resolution ({@link #RES}× the skin's
 * pixels): a painted eye per type over the skin, then its iris and halo again with additive,
 * full-bright blending (the charged-creeper pipeline; 26.3 "eyes" is plain translucent) so open eyes glow. The plane covers face rows 3.5–5.5, where the Steve and
 * Alex skins (and most others) have their eyes, and sits just over the skin, under the hat layer.
 * Iris colours match the eye items (art.py EYE_IRIS).
 */
public final class EyeFaceLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Which open eye the avatar has, or absent. */
    public static final ContextKey<MysticEyeType> OPEN_EYE = new ContextKey<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "open_eye"));

    private static final int RES = 16, W = 8 * RES, H = 2 * RES;
    private static final ModelPart PLANE;
    static {
        MeshDefinition mesh = new MeshDefinition();
        // Face rows 3.5..5.5 (head box y -8..0), 0.05 skin px in front of the face (z = -4).
        mesh.getRoot().addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4 * RES, -4.5f * RES, -4.05f * RES, W, H, 0, Set.of(Direction.NORTH)), PartPose.ZERO);
        PLANE = LayerDefinition.create(mesh, W, H).bakeRoot().getChild("eyes");
    }
    private static final Map<MysticEyeType, RenderType[]> TYPES = new EnumMap<>(MysticEyeType.class);

    public EyeFaceLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    /** Render-state modifier: copies the open eye from the player's attachment. */
    public static void extract(net.minecraft.world.entity.Avatar avatar, AvatarRenderState state) {
        if (!(avatar instanceof Player p)) return;
        EyeState s = p.getData(ModAttachments.EYES);
        state.setRenderData(OPEN_EYE, s.active() && s.eye().getItem() instanceof MysticEyeItem eye ? eye.type() : null);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        MysticEyeType type = state.getRenderData(OPEN_EYE);
        if (type == null || state.isInvisible) return;
        RenderType[] rt = TYPES.computeIfAbsent(type, EyeFaceLayer::build);
        pose.pushPose();
        getParentModel().root().translateAndRotate(pose);
        getParentModel().head.translateAndRotate(pose);
        pose.scale(1f / RES, 1f / RES, 1f / RES);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
        out.submitModelPart(PLANE, pose, rt[0], light, overlay, null, -1);
        float pulse = 0.8f + 0.2f * Mth.sin(state.ageInTicks * 0.15f);
        out.submitModelPart(PLANE, pose, rt[1], LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null,
                ARGB.scaleRGB(0xFFFFFFFF, pulse));
        pose.popPose();
    }

    // ---- painting ----------------------------------------------------------------------------

    private static int iris(MysticEyeType t) {
        return switch (t) {
            case CHARM -> 0xE0405A; case BINDING -> 0x3A8CE8; case FLAME -> 0xFF5A2A; case PRECOGNITION -> 0x9A6CFF;
            case ILLUSION -> 0x3ACF72; case JINX -> 0x8C8C94; case RETROCOGNITION -> 0xB0784A; case COMPULSION -> 0xD040B8;
            case DISTORTION -> 0x2FC8B8; case ENCHANTMENT -> 0xF2C84A; case SEEING_EMOTIONS -> 0x2FA86A;
            case PETRIFICATION -> 0xC8B8F0; case DEATH_PERCEPTION -> 0x4AA8FF;
        };
    }

    private static RenderType[] build(MysticEyeType t) {
        int[] eye = new int[W * H], glow = new int[W * H];
        paint(eye, glow, t, 2 * RES, -1);   // image left: the model's right eye, wing pointing outward
        paint(eye, glow, t, 6 * RES, 1);
        return new RenderType[]{RenderTypes.entityTranslucent(upload(eye, t, "eye")), RenderTypes.energySwirl(upload(glow, t, "glow"), 0, 0)};
    }

    /** One almond eye centred at column cx; side -1/+1 picks which corner carries the lash wing. */
    static void paint(int[] eye, int[] glow, MysticEyeType t, int cx, int side) {
        int col = iris(t);
        float cy = H / 2f, hw = 21, hh = 10;
        float icx = cx + 0.5f, icy = cy + 1.5f, ir = 8.5f, pr = 3.4f;
        for (int y = 0; y < H; y++) {
            for (int x = cx - 40; x < cx + 40; x++) {
                if (x < 0 || x >= W) continue;
                float u = (x + 0.5f - cx) / hw, v = (y + 0.5f - cy) / hh;
                float lift = 0.18f * u * side;                          // outer corner sits a touch higher
                float top = -(float) Math.pow(Math.max(0, 1 - u * u), 0.55) - lift;
                float bot = 0.85f * (float) Math.pow(Math.max(0, 1 - u * u), 0.9) - lift;
                int i = y * W + x;
                // halo for the glow pass: around the iris, falling off softly
                float dI = (float) Math.hypot(x + 0.5f - icx, y + 0.5f - icy);
                float halo = Mth.clamp(1 - (dI - ir) / 9f, 0, 1);
                boolean inside = Math.abs(u) < 1 && v > top && v < bot;
                if (!inside) {
                    // upper lash line and its wing, just outside the lid
                    boolean lash = Math.abs(u) < 1.12f && v <= top && v > top - (0.28f + (u * side > 0.4f ? 0.25f : 0));
                    if (lash) eye[i] = 0xFF1A1218;
                    else if (Math.abs(u) < 0.9f && v >= bot && v < bot + 0.12f) eye[i] = 0xB04A3438;   // lower lid
                    else if (halo > 0) glow[i] = shade(col, halo * halo * 0.35f);
                    continue;
                }
                float lidShade = Mth.clamp((v - top) / 0.55f, 0, 1);    // the upper lid casts a shadow
                int c = mix(lidShade, 0xC8BCC4, 0xF6F2F2);
                if (dI < ir) {
                    float k = dI / ir, down = (y + 0.5f - (icy - ir)) / (2 * ir);
                    c = mix(Mth.clamp(down, 0, 1), ARGB.scaleRGB(0xFF000000 | col, 0.45f), mix(0.35f, col, 0xFFFFFF));
                    if (k > 0.82f) c = ARGB.scaleRGB(0xFF000000 | col, 0.4f);                                    // limbal ring
                    boolean pupil = t == MysticEyeType.PETRIFICATION   // Cybele's square pupil
                            ? Math.abs(x + 0.5f - icx) < 3.6f && Math.abs(y + 0.5f - icy) < 3.6f
                            : dI < pr * (t == MysticEyeType.DEATH_PERCEPTION ? 0.6f : 1f);
                    if (pupil) c = 0x0E0A12;
                    c = mix(0.45f * (1 - lidShade), c, 0x000000);
                    glow[i] = shade(col, (pupil ? 0.15f : 0.85f) * (0.5f + 0.5f * lidShade));
                } else if (halo > 0) glow[i] = shade(col, halo * 0.25f);
                // highlights: a large one up-left, a small one low-right; out at the iris rim for
                // Petrification, so they don't bite into the square pupil
                float hl = t == MysticEyeType.PETRIFICATION ? 5.6f : 3.5f, hs = t == MysticEyeType.PETRIFICATION ? 5f : 3f;
                if (Math.hypot(x + 0.5f - (icx - hl), y + 0.5f - (icy - hl)) < (hl > 4 ? 1.5f : 2.1f)
                        || Math.hypot(x + 0.5f - (icx + hs), y + 0.5f - (icy + hs)) < 1.1f) {
                    c = 0xFFFFFF;
                    glow[i] = 0xFFFFFFFF;
                }
                eye[i] = 0xFF000000 | c;
            }
        }
    }

    /** sRGB blend of two opaque colours (srgbLerp also blends alpha, so inputs need it set). */
    private static int mix(float t, int a, int b) {
        return ARGB.srgbLerp(t, 0xFF000000 | a, 0xFF000000 | b);
    }

    /** Additive blending ignores alpha: the strength goes into the colour. */
    private static int shade(int rgb, float k) {
        return ARGB.scaleRGB(0xFF000000 | rgb, Mth.clamp(k, 0, 1));
    }

    private static Identifier upload(int[] px, MysticEyeType t, String kind) {
        NativeImage img = new NativeImage(W, H, true);
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) img.setPixel(x, y, px[y * W + x]);
        Identifier loc = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "dynamic/eyes_" + t.getSerializedName() + "_" + kind);
        Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(loc::toString, img));
        return loc;
    }
}
