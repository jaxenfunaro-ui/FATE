package com.fatemagecraft.client.vfx;

import com.fatemagecraft.FateMagecraft;
import com.fatemagecraft.grail.ServantEntity;
import com.fatemagecraft.grail.ServantKind;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.Map;

/**
 * Servants with GeckoLib: one player-shaped rig and animation set for all of them
 * ({@code geckolib/models|animations/entity/servant}); a Servant may have its own body on those same bones
 * ({@code geckolib/models/entity/servant_<kind>}) and its own skin ({@code textures/entity/servant/<kind>.png}).
 * Until they are made it wears the shared body and the base skin.
 */
public class ServantRenderer extends GeoEntityRenderer<ServantEntity, ServantRenderer.State> {
    public static class State extends LivingEntityRenderState implements GeoRenderState {}

    static final DataTicket<ServantKind> KIND = DataTicket.create("fatemagecraft_servant_kind", ServantKind.class);
    private static final Identifier RIG = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "entity/servant");
    private static final Map<ServantKind, Identifier> SKINS = new EnumMap<>(ServantKind.class);
    private static final Map<ServantKind, Identifier> RIGS = new EnumMap<>(ServantKind.class);

    public ServantRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.5f;
    }

    @Override
    public State createRenderState(ServantEntity entity, Void relatedObject) { return new State(); }

    @Override
    public void extractRenderState(ServantEntity e, State s, float partialTick) {
        s.addGeckolibData(KIND, e.kind());
        super.extractRenderState(e, s, partialTick);
        s.addGeckolibData(KIND, e.kind());
    }

    /** Heracles, 253 cm, drawn {@link ServantEntity#HERACLES_SCALE} times a player's size like his hitbox [gap-fill: one scale]. */
    @Override
    public void scaleModelForRender(com.geckolib.renderer.base.RenderPassInfo<State> info, float widthScale, float heightScale) {
        float k = info.getGeckolibData(KIND) == ServantKind.HERACLES ? ServantEntity.HERACLES_SCALE : 1f;
        super.scaleModelForRender(info, widthScale * k, heightScale * k);
    }

    static Identifier skin(ServantKind k) {
        return SKINS.computeIfAbsent(k, kind -> {
            Identifier own = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/entity/servant/" + kind.id() + ".png");
            return Minecraft.getInstance().getResourceManager().getResource(own).isPresent()
                    ? own : Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "textures/entity/servant/base.png");
        });
    }

    /** A Servant's own body ({@code entity/servant_<kind>}: the shared bones plus its hair, armour, cloth), or the shared one. */
    static Identifier rig(ServantKind k) {
        return RIGS.computeIfAbsent(k, kind -> {
            String id = kind == ServantKind.ARTORIA_ALTER ? ServantKind.ARTORIA.id() : kind.id();   // Alter: Artoria's body, blackened skin
            Identifier own = Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID, "entity/servant_" + id);
            return Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(FateMagecraft.MOD_ID,
                    "geckolib/models/entity/servant_" + id + ".geo.json")).isPresent() ? own : RIG;
        });
    }

    static final class Model extends GeoModel<ServantEntity> {
        @Override public Identifier getModelResource(GeoRenderState s) { return rig(s.getOrDefaultGeckolibData(KIND, ServantKind.ARTORIA)); }

        @Override
        public Identifier getTextureResource(GeoRenderState s) {
            return skin(s.getOrDefaultGeckolibData(KIND, ServantKind.ARTORIA));
        }

        @Override public Identifier getAnimationResource(ServantEntity e) { return RIG; }

        @Override
        public void addAdditionalStateData(ServantEntity e, Object relatedObject, GeoRenderState s) {
            s.addGeckolibData(KIND, e.kind());
        }
    }
}
