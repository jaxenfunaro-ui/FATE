package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.familiar.FamiliarEntity;
import com.fatemagecraft.familiar.FamiliarKind;
import com.fatemagecraft.registry.ModItems;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.geckolib.renderer.layer.builtin.BlockAndItemGeoLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws familiars with GeckoLib. Each kind has a rig and keyframed animations built in Blockbench
 * ({@code geckolib/models|animations/entity/familiar/<kind>}). Trimmau, the owl, the jade bird, the Storch Ritter and Zähre are full
 * GeckoLib models with their own cubes and texture. The other kinds' bones carry no geometry; each bone carries one part model, a Blockbench mesh (OBJ) or cube item model of
 * {@code familiar_model} selected by custom model data, authored with its joint at the model centre
 * and facing south, so it is drawn at the bone's pivot turned to face the rig's front (north).
 */
public class FamiliarRenderer extends GeoEntityRenderer<FamiliarEntity, FamiliarRenderer.State> {
    public static class State extends LivingEntityRenderState implements GeoRenderState {
        public FamiliarKind kind = FamiliarKind.AMETHYST_OWL;
        public boolean worn;
        final Map<String, ItemStackRenderState> parts = new HashMap<>();
    }

    static final DataTicket<FamiliarKind> KIND = DataTicket.create("fatemagecraft_familiar_kind", FamiliarKind.class);

    /** Bone names per kind; every bone carries the part model {@code <kind>_<bone>}. */
    static List<String> bonesOf(FamiliarKind kind) {
        return switch (kind) {
            case CREST_WORM -> List.of("head", "seg_0", "seg_1", "seg_2", "seg_3", "tail");
            case TRIMMAU, AMETHYST_OWL, JADE_BIRD, STORCH_RITTER, ZAHRE -> List.of(); // full GeckoLib models: their cubes carry their own texture
            default -> List.of("body", "head", "wing_r", "wing_l");
        };
    }

    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    private static ItemStack stack(String part) {
        return STACKS.computeIfAbsent(part, p -> {
            ItemStack s = new ItemStack(ModItems.FAMILIAR_MODEL.get());
            s.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(p), List.of()));
            return s;
        });
    }

    public FamiliarRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.25f;
        withRenderLayer(r -> new Parts(context, r));
        withRenderLayer(r -> new AutoGlowingGeoLayer<>(r) {   // Einzbern wire glows: <texture>_glowmask.png, full-bright
            @Override
            public void submitRenderTask(RenderPassInfo<State> info, SubmitNodeCollector collector) {
                FamiliarKind k = info.renderState().kind;
                if (k == FamiliarKind.STORCH_RITTER || k == FamiliarKind.ZAHRE) super.submitRenderTask(info, collector);
            }
        });
    }

    @Override
    public State createRenderState(FamiliarEntity entity, Void relatedObject) {
        return new State();
    }

    @Override
    public void extractRenderState(FamiliarEntity e, State s, float partialTick) {
        s.kind = e.kind();
        s.worn = e.isWorn();
        s.addGeckolibData(KIND, e.kind());
        super.extractRenderState(e, s, partialTick);
        s.addGeckolibData(KIND, e.kind());
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.worn) return; // Trimmau worn as armour is unseen
        super.submit(s, pose, collector, camera);
    }

    /** The wire eagle is a great raptor; Trimmau stands a little under a player. */
    @Override
    public void scaleModelForRender(RenderPassInfo<State> info, float width, float height) {
        float f = switch (info.renderState().kind) {
            case WIRE_EAGLE -> 1.6f;
            case TRIMMAU -> 0.9f;
            default -> 1f;
        };
        super.scaleModelForRender(info, width * f, height * f);
    }

    /** Rig, animations and texture per kind (Trimmau's, the owl's and the jade bird's bones hold cubes; the others carry parts). */
    static final class Model extends GeoModel<FamiliarEntity> {
        private static FamiliarKind kind(GeoRenderState s) {
            return s.getOrDefaultGeckolibData(KIND, FamiliarKind.AMETHYST_OWL);
        }

        private static Identifier rig(FamiliarKind k) {
            return Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "entity/familiar/" + k.id());
        }

        @Override
        public Identifier getModelResource(GeoRenderState s) {
            return rig(kind(s));
        }

        @Override
        public Identifier getTextureResource(GeoRenderState s) {
            FamiliarKind k = kind(s);
            boolean full = k == FamiliarKind.TRIMMAU || k == FamiliarKind.AMETHYST_OWL || k == FamiliarKind.JADE_BIRD
                    || k == FamiliarKind.STORCH_RITTER || k == FamiliarKind.ZAHRE; // copilot-built, 2 px per UV unit
            return Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID,
                    (full ? "textures/entity/familiar/" : "textures/item/familiar/") + k.id() + ".png");
        }

        @Override
        public Identifier getAnimationResource(FamiliarEntity e) {
            return rig(e.kind());
        }

        @Override
        public void addAdditionalStateData(FamiliarEntity e, Object relatedObject, GeoRenderState s) {
            s.addGeckolibData(KIND, e.kind());
        }
    }

    /** One part model per bone, drawn at the bone's pivot. */
    static final class Parts extends BlockAndItemGeoLayer<FamiliarEntity, Void, State> {
        Parts(EntityRendererProvider.Context context, GeoRenderer<FamiliarEntity, Void, State> renderer) {
            super(context, renderer);
        }

        @Override
        protected List<RenderData> getRelevantBones(FamiliarEntity e, Void relatedObject, State s, float partialTick) {
            List<RenderData> out = new ArrayList<>();
            for (String bone : bonesOf(s.kind)) {
                String part = s.kind.id() + "_" + bone;
                ItemStackRenderState item = s.parts.computeIfAbsent(part, p -> new ItemStackRenderState());
                itemModelResolver.updateForNonLiving(item, stack(part), ItemDisplayContext.NONE, e);
                out.add(RenderData.item(bone, ItemDisplayContext.NONE, item));
            }
            return out;
        }

        @Override
        public void addRenderData(FamiliarEntity e, Void relatedObject, State s, float partialTick) {
            s.addGeckolibData(CONTENTS, getRelevantBones(e, relatedObject, s, partialTick));
        }

        @Override
        protected void submitItemStackRender(PoseStack pose, GeoBone bone, ItemStackRenderState item, ItemDisplayContext context,
                                             State s, SubmitNodeCollector collector, int light) {
            pose.pushPose();
            pose.rotate(Axis.YP.rotationDegrees(180)); // parts face south; the rig faces north
            item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, s.outlineColor);
            pose.popPose();
        }
    }
}
