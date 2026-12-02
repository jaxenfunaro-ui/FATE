package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.eye.EyeState;
import com.fatemagecraft.eye.MysticEyeItem;
import com.fatemagecraft.eye.MysticEyeKillersItem;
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
import org.jspecify.annotations.Nullable;

import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Open Mystic Eyes drawn over the player's own eyes in high resolution ({@link #RES}× the skin's
 * pixels): a painted eye per type over the skin, then its iris and halo again with additive,
 * full-bright blending (the charged-creeper pipeline; 26.3 "eyes" is plain translucent) so open eyes glow. The plane covers face rows 3.5–5.5, where the Steve and
 * Alex skins (and most others) have their eyes, and sits just over the skin, under the hat layer.
 * Iris colours match the eye items (art.py EYE_IRIS) and follow canon: "Normal Mystic Eyes shine red
 * or green, strong ones glow a luminous Gold"; Faker's Compulsion glows orange, Fujino's Distortion
 * is blood-red, Yvette's eyes are ruby and malachite, Shiki's Death Perception blue. Opening and closing animate: the upper lid
 * and its lashes sweep up from the lower lid over {@link #OPEN_TICKS} (down over
 * {@link #CLOSE_TICKS} when closing) through {@link #FRAMES} baked frames, and the glow flares
 * while the eyes open. Behind the painted eye, the skin's own eye pixels (face row 4, columns 1-2
 * and 5-6) are covered with eyelid skin, coloured from the skin beside them (columns 0, 3, 4, 7),
 * so they never show through a closed or half-open lid. While an eye is worn but closed, the closed
 * lids stay on the face. Mystic Eye Killers worn on the head are drawn here too, at the same
 * resolution: thin dark rims in front of the skin's hat layer, near-clear lenses with a glare streak,
 * and temples back along the sides of the head.
 */
public final class EyeFaceLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Which open eye the avatar has, or absent. */
    public static final ContextKey<MysticEyeType> OPEN_EYE = new ContextKey<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "open_eye"));
    /** The style of Mystic Eye Killers worn on the head, or absent. */
    public static final ContextKey<MysticEyeKillersItem.Style> KILLERS = new ContextKey<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "eye_killers"));
    /** How far the lids are open, 0..1. */
    public static final ContextKey<Float> OPENNESS = new ContextKey<>(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "eye_openness"));
    static final float OPEN_TICKS = 6, CLOSE_TICKS = 4;
    /** Lid frames from closed (0) to open (FRAMES - 1). */
    static final int FRAMES = 5;

    private static final int RES = 64, W = 8 * RES, H = 2 * RES;
    /** Hi-res pixels per design unit: the eye is laid out in units of 1/16 skin pixel. */
    private static final float S = RES / 16f;
    private static final ModelPart PLANE, LID_SKIN, LIDS_PART, GLASSES, TEMPLES;
    /** The glasses' front spans the hat layer's 9 px; x in its texture starts at face column -0.5. */
    private static final int GW = 9 * RES;
    private static final Map<MysticEyeKillersItem.Style, RenderType> GLASSES_TYPES = new EnumMap<>(MysticEyeKillersItem.Style.class);

    /**
     * Each style's frames, in skin pixels: lens half-width and half-height, corner radius, rim
     * thickness, how far below the eye line the lenses sit, whether the rim runs along the top only,
     * and the frame's lit and shadowed colours.
     */
    record Frames(float hx, float hy, float r, float rim, float drop, boolean halfRim, int light, int dark) {
        static Frames of(MysticEyeKillersItem.Style s) {
            return switch (s) {
                case SHIKI -> new Frames(1.62f, 0.78f, 0.38f, 0.11f, 0, false, 0x3A3440, 0xFF18141C);   // thin rounded rectangles
                case CIEL -> new Frames(1.55f, 0.84f, 0.72f, 0.09f, 0, false, 0x3A3448, 0xFF1A1622);    // thin, rounder ovals
                case MIKIYA -> new Frames(1.72f, 0.82f, 0.12f, 0.26f, 0, false, 0x2A2A2E, 0xFF0C0C10);  // thick black rectangles
                case TOUKO -> new Frames(1.58f, 0.52f, 0.14f, 0.09f, 0.14f, false, 0x4A3A34, 0xFF221814); // narrow, low on the nose
                case MASH -> new Frames(1.6f, 0.8f, 0.42f, 0.14f, 0, true, 0x3A3044, 0xFF161220);      // half-rim: along the top only
            };
        }
    }
    static {
        MeshDefinition mesh = new MeshDefinition();
        // Face rows 3.5..5.5 (head box y -8..0), 0.05 skin px in front of the face (z = -4).
        mesh.getRoot().addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4 * RES, -4.5f * RES, -4.05f * RES, W, H, 0, Set.of(Direction.NORTH)), PartPose.ZERO);
        PLANE = LayerDefinition.create(mesh, W, H).bakeRoot().getChild("eyes");
        // The upper lid's skin over the eye, just behind the eye plane (tinted per skin).
        MeshDefinition lidSkin = new MeshDefinition();
        lidSkin.getRoot().addOrReplaceChild("lid_skin", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4 * RES, -4.5f * RES, -4.04f * RES, W, H, 0, Set.of(Direction.NORTH)), PartPose.ZERO);
        LID_SKIN = LayerDefinition.create(lidSkin, W, H).bakeRoot().getChild("lid_skin");
        // The skin's eye pixels, row 4 (y -4..-3) at columns 1-2 and 5-6; between the face and the eyes.
        MeshDefinition lids = new MeshDefinition();
        lids.getRoot().addOrReplaceChild("lids", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-3 * RES, -4 * RES, -4.03f * RES, 2 * RES, RES, 0, Set.of(Direction.NORTH))
                .addBox(RES, -4 * RES, -4.03f * RES, 2 * RES, RES, 0, Set.of(Direction.NORTH)), PartPose.ZERO);
        LIDS_PART = LayerDefinition.create(lids, 1, 1).bakeRoot().getChild("lids");
        // Glasses: in front of the hat layer (its face is at z -4.5, 9 px wide), temples along its sides.
        MeshDefinition glasses = new MeshDefinition();
        glasses.getRoot().addOrReplaceChild("front", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4.5f * RES, -4.5f * RES, -4.6f * RES, GW, H, 0, Set.of(Direction.NORTH)), PartPose.ZERO);
        GLASSES = LayerDefinition.create(glasses, GW, H).bakeRoot().getChild("front");
        float tw = 0.08f * RES, th = 0.14f * RES, ty = -4.32f * RES;   // temple thickness, height, top
        MeshDefinition temples = new MeshDefinition();
        temples.getRoot().addOrReplaceChild("temples", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4.5f * RES - tw, ty, -4.6f * RES, tw, th, 4.1f * RES)
                .addBox(4.5f * RES, ty, -4.6f * RES, tw, th, 4.1f * RES), PartPose.ZERO);
        TEMPLES = LayerDefinition.create(temples, 1, 1).bakeRoot().getChild("temples");
    }
    /** Eyelid colour per skin texture. */
    private static final Map<Identifier, Integer> LID_COLOR = new HashMap<>();
    private static @Nullable RenderType white;
    /** Per type: [frame][eye, glow]. */
    private static final Map<MysticEyeType, RenderType[][]> TYPES = new EnumMap<>(MysticEyeType.class);
    /** Where each player's lids are; weak keys drop players that leave. */
    private static final Map<Player, Lids> LIDS = new WeakHashMap<>();

    /** The eye last shown, whether it is opening, and the openness and time of the last change. */
    private static final class Lids {
        MysticEyeType type;
        boolean open;
        float from, since;

        float at(float now) {
            // Clamped both ways: a player re-added with the same entity id (respawn, tracking again)
            // can match this entry with a younger age, so dt can be negative, and an openness
            // outside 0..1 indexed past the lid-frame array and crashed the render thread.
            float dt = Math.max(0, now - since);
            float v = open ? from + dt / OPEN_TICKS : from - dt / CLOSE_TICKS;
            return v < 0 ? 0 : Math.min(1, v);
        }
    }

    public EyeFaceLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    /** Render-state modifier: copies the open eye from the player's attachment. */
    public static void extract(net.minecraft.world.entity.Avatar avatar, AvatarRenderState state) {
        if (!(avatar instanceof Player p)) return;
        state.setRenderData(KILLERS, p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).getItem()
                instanceof MysticEyeKillersItem k ? k.style() : null);
        EyeState s = p.getData(ModAttachments.EYES);
        // A worn eye keeps its closed lids on the face; with no eye in the slot the face is left alone.
        MysticEyeType worn = s.eye().getItem() instanceof MysticEyeItem eye ? eye.type() : null;
        boolean active = s.active() && worn != null;
        Lids l = LIDS.get(p);
        float t = state.ageInTicks;
        if (l == null) {
            if (worn == null) { state.setRenderData(OPEN_EYE, null); return; }
            LIDS.put(p, l = new Lids());   // first seen shut, so first sight of open eyes animates too
        }
        if (t < l.since) l.since = t;   // a re-added entity starts its age again
        if (active != l.open) {
            l.from = l.at(t);
            l.since = t;
            l.open = active;
        }
        if (worn != null) l.type = worn;   // closing after the eye is taken out keeps showing it
        float open = l.at(t);
        if (worn == null && open == 0) {
            LIDS.remove(p);
            state.setRenderData(OPEN_EYE, null);
            return;
        }
        state.setRenderData(OPEN_EYE, l.type);
        state.setRenderData(OPENNESS, open);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        MysticEyeType type = state.getRenderData(OPEN_EYE);
        MysticEyeKillersItem.Style glassStyle = state.getRenderData(KILLERS);
        boolean glasses = glassStyle != null;
        if (state.isInvisible || (type == null && !glasses)) return;
        pose.pushPose();
        getParentModel().root().translateAndRotate(pose);
        getParentModel().head.translateAndRotate(pose);
        pose.scale(1f / RES, 1f / RES, 1f / RES);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
        if (type != null) submitEyes(pose, out, light, overlay, state, type);
        if (glasses) {
            out.submitModelPart(TEMPLES, pose, white(), light, overlay, null, Frames.of(glassStyle).dark);
            out.submitModelPart(GLASSES, pose, GLASSES_TYPES.computeIfAbsent(glassStyle, EyeFaceLayer::glassesType), light, overlay, null, -1);
        }
        pose.popPose();
    }

    private void submitEyes(PoseStack pose, SubmitNodeCollector out, int light, int overlay, AvatarRenderState state, MysticEyeType type) {
        float open = state.getRenderData(OPENNESS) instanceof Float f ? f : 1f;
        float eased = open * open * (3 - 2 * open);
        RenderType[] rt = TYPES.computeIfAbsent(type, EyeFaceLayer::build)[Math.round(eased * (FRAMES - 1))];
        int lidColor = LID_COLOR.computeIfAbsent(state.skin.body().texturePath(), EyeFaceLayer::lidColor);
        out.submitModelPart(LIDS_PART, pose, white(), light, overlay, null, lidColor);
        if (open < 1) out.submitModelPart(LID_SKIN, pose, rt[2], light, overlay, null, lidColor);
        out.submitModelPart(PLANE, pose, rt[0], light, overlay, null, -1);
        float pulse = 0.8f + 0.2f * Mth.sin(state.ageInTicks * 0.15f);
        if (open > 0) out.submitModelPart(PLANE, pose, rt[1], LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null,
                ARGB.scaleRGB(0xFFFFFFFF, pulse));
        if (open > 0 && open < 1)   // a flare as the eyes open: the glow again, strongest half-way
            out.submitModelPart(PLANE, pose, rt[1], LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null,
                    ARGB.scaleRGB(0xFFFFFFFF, Mth.sin(open * Mth.PI)));
    }

    private static RenderType glassesType(MysticEyeKillersItem.Style style) {
        {
            int[] px = new int[GW * H];
            paintGlasses(px, Frames.of(style));
            NativeImage img = new NativeImage(GW, H, true);
            for (int y = 0; y < H; y++) for (int x = 0; x < GW; x++) img.setPixel(x, y, px[y * GW + x]);
            Identifier loc = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "dynamic/mystic_eye_killers_" + style.id);
            Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(loc::toString, img));
            return RenderTypes.entityTranslucent(loc);
        }
    }

    /**
     * Mystic Eye Killers over the eye rows: two rounded lenses centred on the eyes, a thin dark
     * rim, a bridge and the end pieces out to the temples. Units: skin pixels, plane rows 3.5..5.5.
     */
    static void paintGlasses(int[] px, Frames st) {
        float aa = 1f / RES, t = st.rim(), ly = 1.0f + st.drop();      // rim thickness, lens centre line
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < GW; x++) {
                float fx = (x + 0.5f) / RES - 0.5f, fy = (y + 0.5f) / RES;     // fy 1.0 = the eye centre line
                float rim = 0, glass = 0, glare = 0;
                for (float lc : new float[]{2, 6}) {
                    float sd = roundRect(fx - lc, fy - ly, st.hx(), st.hy(), st.r());
                    float r1 = edge(t / 2 - Math.abs(sd), aa);
                    if (st.halfRim()) r1 *= edge(ly - 0.05f - fy, 0.12f);    // the rim fades out below the lens's middle
                    rim = Math.max(rim, r1);
                    float in = edge(-sd - t / 2, aa);
                    glass = Math.max(glass, in);
                    // two glare streaks across the upper outer part of each lens
                    float d = (fx - lc) + (fy - ly) * 1.3f;
                    glare = Math.max(glare, in * Math.max(edge(0.07f - Math.abs(d + 0.75f), aa), 0.6f * edge(0.035f - Math.abs(d + 0.52f), aa)));
                }
                // bridge: a shallow arch between the lenses; end pieces from the outer rims to the head's sides
                float arch = 0.58f - 0.12f * (1 - (fx - 4) * (fx - 4) / 0.36f);
                float bridge = Math.abs(fx - 4) < 4 - st.hx() + t ? edge(t / 2 - Math.abs(fy - arch - st.drop()), aa) : 0;
                float ends = (fx < 2 - st.hx() + t / 2 || fx > 6 + st.hx() - t / 2) ? edge(Math.max(0.07f, t / 2) - Math.abs(fy - 0.25f), aa) : 0;
                float frame = Math.max(rim, Math.max(bridge, ends));
                int c;
                float a;
                if (frame > 0) {
                    c = mix(Mth.clamp(fy - 0.3f, 0, 1) * 0.5f, st.light(), st.dark() & 0xFFFFFF);   // lit along the top
                    a = frame;
                } else if (glare > 0) {
                    c = 0xFFFFFF;
                    a = 0.1f + 0.35f * glare;
                } else if (glass > 0) {
                    c = 0xC8DCF0;
                    a = 0.1f * glass;
                } else continue;
                px[y * GW + x] = ARGB.color(Math.round(a * 255), c);
            }
        }
    }

    /** Signed distance to a rounded rectangle of half-size (hx, hy) and corner radius r. */
    private static float roundRect(float dx, float dy, float hx, float hy, float r) {
        float qx = Math.abs(dx) - hx + r, qy = Math.abs(dy) - hy + r;
        return (float) Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - r;
    }

    /** A 1x1 white texture, tinted with the lid colour. */
    private static RenderType white() {
        if (white == null) {
            NativeImage img = new NativeImage(1, 1, false);
            img.setPixel(0, 0, 0xFFFFFFFF);
            Identifier loc = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "dynamic/eyelid_white");
            Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(loc::toString, img));
            white = RenderTypes.entityCutout(loc);
        }
        return white;
    }

    /**
     * The average of the face pixels beside the eyes (row 4, columns 0, 3, 4, 7). Downloaded skins
     * keep their pixels in a DynamicTexture; the built-in skins are read from their resource.
     */
    static int lidColor(Identifier skin) {
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.getTextureManager().getTexture(skin) instanceof DynamicTexture d && d.getPixels() != null)
                return besideEyes(d.getPixels());
            try (InputStream in = mc.getResourceManager().open(skin); NativeImage img = NativeImage.read(in)) {
                return besideEyes(img);
            }
        } catch (Exception e) {
            return 0xFFB57B58;   // shortcut: a Steve-like tone when the skin can't be read; fine for rare odd skins
        }
    }

    private static int besideEyes(NativeImage img) {
        int scale = Math.max(1, img.getWidth() / 64), r = 0, g = 0, b = 0, n = 0;
        for (int col : new int[]{0, 3, 4, 7}) {
            int c = img.getPixel((8 + col) * scale + scale / 2, 12 * scale + scale / 2);
            if (ARGB.alpha(c) < 128) continue;
            r += ARGB.red(c); g += ARGB.green(c); b += ARGB.blue(c); n++;
        }
        return n == 0 ? 0xFFB57B58 : ARGB.color(255, r / n, g / n, b / n);
    }

    // ---- painting ----------------------------------------------------------------------------

    private static int iris(MysticEyeType t) {
        return switch (t) {
            case CHARM -> 0xC8283E; case BINDING -> 0xE04A3A; case FLAME -> 0xE0115F; case PRECOGNITION -> 0x7ADF9A;
            case ILLUSION -> 0x3ACF72; case JINX -> 0x9A1A2A; case RETROCOGNITION -> 0x1E7A48; case COMPULSION -> 0xFF8A2A;
            case DISTORTION -> 0x8A0A14; case ENCHANTMENT -> 0xF2C84A; case SEEING_EMOTIONS -> 0x2FA86A;
            case PETRIFICATION -> 0xC8B8F0; case DEATH_PERCEPTION -> 0x4AA8FF;
        };
    }

    private static RenderType[][] build(MysticEyeType t) {
        RenderType[][] frames = new RenderType[FRAMES][];
        for (int f = 0; f < FRAMES; f++) {
            int[] eye = new int[W * H], glow = new int[W * H], lid = new int[W * H];
            float open = f / (FRAMES - 1f);
            paint(eye, glow, lid, t, 2 * RES, -1, open);   // image left: the model's right eye, wing pointing outward
            paint(eye, glow, lid, t, 6 * RES, 1, open);
            frames[f] = new RenderType[]{RenderTypes.entityTranslucent(upload(eye, t, "eye_" + f)),
                    RenderTypes.energySwirl(upload(glow, t, "glow_" + f), 0, 0),
                    RenderTypes.entityTranslucent(upload(lid, t, "lid_" + f))};
        }
        return frames;
    }

    /**
     * One almond eye centred at hi-res column cx; side -1/+1 picks which corner carries the lash
     * wing. Laid out in design units (1/16 skin pixel), sampled at {@link #S} pixels per unit, with
     * edges smoothed over one hi-res pixel. {@code open} 0..1 lowers the upper lid, with its lash
     * line and lashes, down to the lower lid; {@code lid} gets the lid's skin over the part of the
     * open eye it covers (white, shaded toward the lash line; tinted with the skin's colour), so a
     * closed eye keeps the open eye's shape. Once the lid is mostly down its lashes hang downward.
     */
    static void paint(int[] eye, int[] glow, int[] lid, MysticEyeType t, int cx, int side, float open) {
        int col = iris(t);
        boolean petri = t == MysticEyeType.PETRIFICATION, death = t == MysticEyeType.DEATH_PERCEPTION;
        float ecx = cx / S, cy = H / S / 2f, hw = 21, hh = 10;
        float icx = ecx + 0.5f, icy = cy + 1.5f, ir = 8.5f, pr = death ? 2.1f : 3.4f;
        float aa = 1 / S;   // one hi-res pixel, in design units
        for (int y = 0; y < H; y++) {
            for (int x = cx - (int) (30 * S); x < cx + (int) (30 * S); x++) {
                if (x < 0 || x >= W) continue;
                float px = (x + 0.5f) / S, py = (y + 0.5f) / S;
                float u = (px - ecx) / hw, v = (py - cy) / hh;
                float lift = 0.18f * u * side;                          // outer corner sits a touch higher
                float w2 = Math.max(0, 1 - u * u);
                float bot = 0.85f * (float) Math.pow(w2, 0.9) - lift;
                float openTop = -(float) Math.pow(w2, 0.55) - lift;
                float top = Mth.lerp(open, bot, openTop);              // the upper lid
                int i = y * W + x;
                float dx = px - icx, dy = py - icy, dI = (float) Math.hypot(dx, dy);
                float halo = Mth.clamp(1 - (dI - ir) / 9f, 0, 1) * open;
                // coverage of the eye opening, smoothed at the lids and corners
                float inTop = (v - top) * hh, inBot = (bot - v) * hh, inSide = (1 - Math.abs(u)) * hw;
                float cover = edge(Math.min(Math.min(inTop, inBot), inSide), aa);
                float almond = edge(Math.min(Math.min((v - openTop) * hh, inBot + 1.5f), inSide), aa);   // the open eye's outline
                float lidA = almond * (1 - cover);
                if (lidA > 0) lid[i] = ARGB.color(Math.round(lidA * 255),
                        mix(Mth.clamp(-inTop / 6f, 0, 1), 0xB4ACAC, 0xFFFFFF));   // shaded toward the lash line

                // ---- around the eye: lash line, separate lashes, lid crease, lower lid
                float wing = u * side > 0.4f ? 5f * (u * side - 0.4f) / 0.6f : 0;       // thickens into the wing
                float lashW = 2.8f + wing, above = -inTop;              // design units above the upper lid
                float lash = Math.abs(u) < (u * side > 0 ? 1.12f : 1f) ? edge(lashW - above, aa) * edge(above + aa, aa) : 0;
                lash = Math.max(lash, open >= 0.2f ? lashes(u * side, above, aa)
                        : lashes(u * side, inTop * 1.6f, aa));         // a lowered lid's lashes hang down
                float crease = Math.abs(u) < 0.8f ? edge(0.7f - Math.abs(above - 6.5f + 2 * u * u), aa) * 0.35f * (1 - Math.abs(u) / 0.8f) : 0;
                float below = -inBot;
                float lower = Math.abs(u) < 0.92f ? edge(1.3f - Math.abs(below - 0.4f), aa) * 0.6f * (1 - Math.abs(u)) : 0;
                int around = 0;
                float aroundA = 0;
                if (crease > 0) { around = 0x3A2228; aroundA = crease; }
                if (lower > aroundA) { around = 0x4A3438; aroundA = lower; }
                if (lash > aroundA) { around = mix(Mth.clamp(above / lashW, 0, 1), 0x241820, 0x100A10); aroundA = lash; }

                if (cover <= 0) {
                    if (aroundA > 0) eye[i] = ARGB.color(Math.round(aroundA * 255), around);
                    if (halo > 0) glow[i] = shade(col, halo * halo * 0.35f);
                    continue;
                }
                // ---- inside: the white, shadowed under the lid, pink at the corners
                float lidShade = Mth.clamp(inTop / 5.5f, 0, 1);
                int c = mix(lidShade, 0xB8AAB4, 0xF7F3F3);
                c = mix(Mth.clamp((Math.abs(u) - 0.7f) / 0.3f, 0, 1) * 0.35f, c, 0xE8A8A8);
                float irisA = edge(ir - dI, aa);
                if (irisA > 0) {
                    float k = dI / ir, down = Mth.clamp((dy + ir) / (2 * ir), 0, 1);
                    float ang = (float) Math.atan2(dy, dx);
                    // radial fibres, a brighter collarette ring, then the dark limbal ring
                    float fibre = 0.5f + 0.5f * Mth.sin(ang * 38 + 2.5f * Mth.sin(ang * 7 + k * 6));
                    int ic = mix(down, ARGB.scaleRGB(0xFF000000 | col, 0.42f), mix(0.4f, col, 0xFFFFFF));
                    ic = ARGB.scaleRGB(ic, 0.82f + 0.3f * fibre * Mth.clamp((k - 0.3f) / 0.2f, 0, 1));
                    ic = mix(0.35f * edge(0.07f - Math.abs(k - 0.48f), 0.05f), ic, mix(0.5f, col, 0xFFFFFF));
                    ic = mix(Mth.clamp((k - 0.72f) / 0.28f, 0, 1) * 0.8f, ic, ARGB.scaleRGB(0xFF000000 | col, 0.25f));
                    float pupilA = petri   // Cybele's square pupil
                            ? Math.min(edge(3.6f - Math.abs(dx), aa), edge(3.6f - Math.abs(dy), aa))
                            : edge(pr - dI, aa);
                    ic = mix(pupilA, ic, 0x0C080E);
                    ic = mix(0.45f * (1 - lidShade), ic, 0x000000);
                    c = mix(irisA, c, ic);
                    float g = (0.5f + 0.5f * lidShade) * (0.85f - 0.7f * pupilA) * (0.75f + 0.25f * fibre);
                    glow[i] = shade(col, g * irisA + halo * 0.25f * (1 - irisA));
                    if (death) glow[i] = shade(0x9AD8FF, Math.max(g, edge(0.06f - Math.abs(k - 0.62f), 0.04f)) * irisA);   // Shiki's ring
                } else if (halo > 0) glow[i] = shade(col, halo * 0.25f);
                // highlights: a soft oval up-left, a dot low-right, a faint arc along the lower iris;
                // out at the rim for Petrification so they don't bite into the square pupil
                float hl = petri ? 5.6f : 3.6f, hs = petri ? 5f : 3.2f;
                float h1 = edge((petri ? 1.5f : 2.2f) - (float) Math.hypot((dx + hl) * 0.8f, dy + hl), aa);
                float h2 = edge(1.1f - (float) Math.hypot(dx - hs, dy - hs), aa);
                float h3 = irisA * edge(0.45f - Math.abs(dI - ir * 0.8f), aa) * Mth.clamp(dy / ir, 0, 1) * 0.35f;
                float h = Math.max(Math.max(h1, h2), h3);
                if (h > 0) {
                    c = mix(h, c, 0xFFFFFF);
                    glow[i] = mix(h, glow[i], 0xFFFFFF);
                }
                if (aroundA > 0) c = mix(aroundA, c, around);
                eye[i] = ARGB.color(Math.round(Math.max(cover, aroundA) * 255), c);
            }
        }
    }

    /** 0..1 coverage of a shape whose signed inside distance is d, smoothed over width w. */
    private static float edge(float d, float w) {
        return Mth.clamp(d / w + 0.5f, 0, 1);
    }

    /** Separate lashes curling up and out from the outer half of the upper lid. */
    private static float lashes(float uOut, float above, float aa) {
        float best = 0;
        for (int j = 0; j < 5; j++) {
            float u0 = 0.25f + 0.17f * j;                              // root along the lid
            float len = 4.5f + 1.3f * j, lean = 0.05f + 0.045f * j;    // outer lashes longer, leaning out
            float tt = Mth.clamp(above / len, 0, 1);
            float along = u0 + lean * tt * tt;                         // curve outward as it rises
            float wdt = 0.9f * (1 - tt) + 0.25f;
            float d = Math.abs(uOut - along) * 21 - wdt;               // 21: the eye's half-width in design units
            if (above >= 0 && above <= len) best = Math.max(best, edge(-d, aa));
        }
        return best;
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
