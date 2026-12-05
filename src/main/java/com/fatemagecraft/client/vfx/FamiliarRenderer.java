package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.familiar.FamiliarEntity;
import com.fatemagecraft.familiar.FamiliarKind;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;


/**
 * Draws familiars with GeckoLib. Each kind is a full model with its own cubes, texture and keyframed
 * animations, built in Blockbench ({@code geckolib/models|animations/entity/familiar/<kind>},
 * {@code textures/entity/familiar/<kind>.png}). The Einzbern wire birds glow through {@code <kind>_glowmask.png}.
 */
public class FamiliarRenderer extends GeoEntityRenderer<FamiliarEntity, FamiliarRenderer.State> {
    public static class State extends LivingEntityRenderState implements GeoRenderState {
        public FamiliarKind kind = FamiliarKind.AMETHYST_OWL;
        public boolean worn;
    }

    static final DataTicket<FamiliarKind> KIND = DataTicket.create("fatemagecraft_familiar_kind", FamiliarKind.class);

    public FamiliarRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.25f;
        withRenderLayer(r -> new AutoGlowingGeoLayer<>(r) {   // Einzbern wire glows: <texture>_glowmask.png, full-bright
            @Override
            public void submitRenderTask(RenderPassInfo<State> info, SubmitNodeCollector collector) {
                FamiliarKind k = info.renderState().kind;
                if (k == FamiliarKind.STORCH_RITTER || k == FamiliarKind.ZAHRE || k == FamiliarKind.WIRE_EAGLE) super.submitRenderTask(info, collector);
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

    /** Trimmau stands a little under a player. */
    @Override
    public void scaleModelForRender(RenderPassInfo<State> info, float width, float height) {
        float f = switch (info.renderState().kind) {
            case TRIMMAU, COMBAT_PUPPET, EYE_AUTOMATON -> 0.9f;
            default -> 1f;
        };
        super.scaleModelForRender(info, width * f, height * f);
    }

    /** Rig, animations and texture per kind . */
    static final class Model extends GeoModel<FamiliarEntity> {
        private static FamiliarKind kind(GeoRenderState s) {
            return s.getOrDefaultGeckolibData(KIND, FamiliarKind.AMETHYST_OWL);
        }

        private static Identifier rig(FamiliarKind k) {
            return Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "entity/" + id(k));
        }

        // shortcut: the puppets borrow Trimmau's and the jade bird's rigs, the cat the Istari dog's, until their own are built (Alchemy step 6)
        private static String id(FamiliarKind k) {
            return switch (k) {
                case COMBAT_PUPPET, EYE_AUTOMATON -> "familiar/trimmau";
                case BRASS_BIRD -> "familiar/jade_bird";
                case ETHER_CAT -> "istari_dog";
                default -> "familiar/" + k.id();
            };
        }

        @Override
        public Identifier getModelResource(GeoRenderState s) {
            return rig(kind(s));
        }

        @Override
        public Identifier getTextureResource(GeoRenderState s) {
            return Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/entity/" + id(kind(s)) + ".png");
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

}
